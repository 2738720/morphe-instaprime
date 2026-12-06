/*
 * Copyright (C) 2026 morphe-instaprime contributors
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * InstaPrime keeps its code in encrypted assets (assets/fonts/roboto_core_N.ttf). The app decrypts
 * them at first launch. These helpers decrypt a core at patch time, edit its smali, and encrypt it
 * again, so the APK the user patches is the only input. No decrypted app code is shipped.
 *
 * Cipher (verified on InstaPrime V8.1 451.0.0.53.80, all 24 cores exact):
 *   asset = XOR( LE32(dex_size) || zlib(dex, 9), KS(index, pos) )
 *   h     = fmix32((index * 0x9e3779b9) ^ pos)
 *   KS    = ((pos * 0x25) ^ h ^ (h >> 8) ^ TABLE[pos & 31]) & 0xFF
 */
package app.morphe.patches.instaprime.core

import app.morphe.patcher.patch.PatchException
import org.jf.baksmali.Baksmali
import org.jf.baksmali.BaksmaliOptions
import org.jf.dexlib2.Opcodes
import org.jf.dexlib2.dexbacked.DexBackedDexFile
import org.jf.smali.Smali
import org.jf.smali.SmaliOptions
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.Deflater
import java.util.zip.Inflater

internal const val INSTAPRIME_CORE_VERSION = "451.0.0.53.80"

private fun loadCipherTable(): ByteArray {
    val text = object {}.javaClass.getResourceAsStream("/cipher-table.txt")
        ?.bufferedReader()?.use { it.readLine() }
        ?: error("cipher-table.txt is missing from the patch resources (see README, build section)")
    require(text.length == 64) { "cipher table must be 32 bytes of hex" }
    return ByteArray(32) { i -> text.substring(2 * i, 2 * i + 2).toInt(16).toByte() }
}

private fun fmix32(input: Int): Int {
    var h = input
    h = h xor (h ushr 16)
    h *= 0x85ebca6bL.toInt()
    h = h xor (h ushr 13)
    h *= 0xc2b2ae35L.toInt()
    h = h xor (h ushr 16)
    return h
}

private fun keyStreamBase(index: Int, pos: Int): Int {
    val h = fmix32((index.toLong() * 0x9e3779b9L).toInt() xor pos)
    return ((pos * 0x25) xor h xor (h shr 8)) and 0xFF
}

private fun xorStream(data: ByteArray, index: Int, table: ByteArray): ByteArray =
    ByteArray(data.size) { p ->
        ((data[p].toInt() and 0xFF) xor ((keyStreamBase(index, p) xor (table[p and 31].toInt() and 0xFF)) and 0xFF)).toByte()
    }

/** Decrypts core [index] (the asset bytes) to the plain dex. */
internal fun decryptCore(asset: ByteArray, index: Int): ByteArray {
    val plain = xorStream(asset, index, loadCipherTable())
    val size = (plain[0].toInt() and 0xFF) or ((plain[1].toInt() and 0xFF) shl 8) or
        ((plain[2].toInt() and 0xFF) shl 16) or ((plain[3].toInt() and 0xFF) shl 24)
    val inflater = Inflater()
    inflater.setInput(plain, 4, plain.size - 4)
    val out = ByteArray(size)
    var n = 0
    while (!inflater.finished() && n < size) {
        val k = inflater.inflate(out, n, size - n)
        if (k == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
        n += k
    }
    inflater.end()
    check(n == size) { "core $index did not inflate to its declared size" }
    return out
}

/** Encrypts a plain dex back to the asset format the app's loader expects. */
internal fun encryptCore(dex: ByteArray, index: Int): ByteArray {
    val deflater = Deflater(9)
    deflater.setInput(dex)
    deflater.finish()
    val zlib = ByteArrayOutputStream()
    val buf = ByteArray(65536)
    while (!deflater.finished()) zlib.write(buf, 0, deflater.deflate(buf))
    deflater.end()
    val z = zlib.toByteArray()
    val plain = ByteArray(4 + z.size)
    plain[0] = dex.size.toByte()
    plain[1] = (dex.size ushr 8).toByte()
    plain[2] = (dex.size ushr 16).toByte()
    plain[3] = (dex.size ushr 24).toByte()
    z.copyInto(plain, 4)
    return xorStream(plain, index, loadCipherTable())
}

/** One smali edit: replace the whole method whose header line starts with [header] by [body]. */
internal class MethodEdit(val classPath: String, val header: String, val body: String)

private fun replaceMethod(text: String, header: String, body: String): String {
    val start = text.indexOf(header)
    require(start >= 0) { "method not found: $header" }
    val endMarker = ".end method"
    val end = text.indexOf(endMarker, start)
    require(end >= 0) { "no .end method after: $header" }
    return text.substring(0, start) + body.trim() + text.substring(end + endMarker.length)
}

/** Disassembles [dex], applies [edits], reassembles, and returns the new dex bytes. */
internal fun editDex(dex: ByteArray, edits: List<MethodEdit>): ByteArray {
    val work = Files.createTempDirectory("instaprime-core").toFile()
    try {
        val smaliDir = File(work, "smali").apply { mkdirs() }
        val dexFile = DexBackedDexFile(Opcodes.getDefault(), dex)
        check(Baksmali.disassembleDexFile(dexFile, smaliDir, Runtime.getRuntime().availableProcessors(), BaksmaliOptions())) {
            "baksmali failed"
        }
        for (edit in edits) {
            val file = File(smaliDir, edit.classPath)
            require(file.isFile) { "class not found in core: ${edit.classPath}" }
            file.writeText(replaceMethod(file.readText(), edit.header, edit.body))
        }
        val files = smaliDir.walkTopDown().filter { it.isFile && it.name.endsWith(".smali") }.map { it.path }.toList()
        val outDex = File(work, "classes.dex")
        val options = SmaliOptions().apply {
            outputDexFile = outDex.path
            jobs = Runtime.getRuntime().availableProcessors()
        }
        check(Smali.assemble(options, files)) { "smali assembly failed" }
        return outDex.readBytes()
    } finally {
        work.deleteRecursively()
    }
}

/** Applies [edits] to core [index] inside the APK's assets: decrypt, edit, re-encrypt, write back. */
internal fun patchCore(assetFile: File, index: Int, edits: List<MethodEdit>) {
    if (!assetFile.isFile) {
        throw PatchException(
            "This APK has no ${assetFile.name}. Use the arm64-v8a InstaPrime $INSTAPRIME_CORE_VERSION build (not the 32-bit armeabi-v7a one).",
        )
    }
    val dex = decryptCore(assetFile.readBytes(), index)
    val newDex = editDex(dex, edits)
    assetFile.writeBytes(encryptCore(newDex, index))
}

// ---------------------------------------------------------------------------------------------
// Smali bodies. These are the same bodies that were verified on the phone for V8.1.
// ---------------------------------------------------------------------------------------------

private const val UNLOCK_EQ = "invoke-virtual {v0, p0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z"

internal fun premiumEdits(): List<MethodEdit> {
    val sub = "com/primemods/module/subscription/SubscriptionManager.smali"
    val sp = "com/primemods/utils/SPUtils.smali"
    val ig = "com/primemods/utils/IGUtils.smali"
    return listOf(
        MethodEdit(sub, ".method public static native A36()Z", """
            .method public static A36()Z
                .registers 1

                const/4 v0, 0x0

                return v0
            .end method
        """),
        MethodEdit(sub, ".method public static native A38(Landroid/content/Context;)Z", """
            .method public static A38(Landroid/content/Context;)Z
                .registers 2

                const/4 v0, 0x1

                return v0
            .end method
        """),
        MethodEdit(sp, ".method public static native getLong(Ljava/lang/String;J)J", """
            .method public static getLong(Ljava/lang/String;J)J
                .registers 5

                const-string v0, "unlock_expiry"

                $UNLOCK_EQ

                move-result v0

                if-eqz v0, :original

                const-wide v0, 4102444800000L

                return-wide v0

                :original
                invoke-static {}, Lcom/primemods/utils/SPUtils;->getPreferences()Landroid/content/SharedPreferences;

                move-result-object v0

                invoke-interface {v0, p0, p1, p2}, Landroid/content/SharedPreferences;->getLong(Ljava/lang/String;J)J

                move-result-wide v0

                return-wide v0
            .end method
        """),
        MethodEdit(sp, ".method public static native getLong(Ljava/lang/String;)J", """
            .method public static getLong(Ljava/lang/String;)J
                .registers 4

                const-string v0, "unlock_expiry"

                $UNLOCK_EQ

                move-result v0

                if-eqz v0, :original

                const-wide v0, 4102444800000L

                return-wide v0

                :original
                invoke-static {}, Lcom/primemods/utils/SPUtils;->getPreferences()Landroid/content/SharedPreferences;

                move-result-object v0

                const-wide/16 v1, 0x0

                invoke-interface {v0, p0, v1, v2}, Landroid/content/SharedPreferences;->getLong(Ljava/lang/String;J)J

                move-result-wide v0

                return-wide v0
            .end method
        """),
        MethodEdit(ig, ".method public static native getIgObject()Ljava/lang/Object;", """
            .method public static getIgObject()Ljava/lang/Object;
                .registers 1

                const-string v0, "welcometoinstaprime"

                return-object v0
            .end method
        """),
        MethodEdit(ig, ".method private static native isPrivate(Ljava/lang/String;Lcom/primemods/presenter/PrivateCallback;)V", """
            .method private static isPrivate(Ljava/lang/String;Lcom/primemods/presenter/PrivateCallback;)V
                .registers 3

                const/4 v0, 0x0

                invoke-interface {p1, v0}, Lcom/primemods/presenter/PrivateCallback;->onResult(Z)V

                return-void
            .end method
        """),
    )
}

internal fun adsEdits(): List<MethodEdit> = listOf(
    MethodEdit("com/primemods/module/subscription/SubscriptionManager.smali",
        ".method private static native initAds(Landroid/content/Context;Ljava/lang/String;)V", """
            .method private static initAds(Landroid/content/Context;Ljava/lang/String;)V
                .registers 2

                return-void
            .end method
        """),
    MethodEdit("com/primemods/InstaPrime.smali", ".method public static native disableAds()Z", """
            .method public static disableAds()Z
                .registers 1

                const/4 v0, 0x1

                return v0
            .end method
        """),
)

internal fun updateCheckEdits(): List<MethodEdit> = listOf(
    MethodEdit("com/primemods/module/notification/UpdateNotification.smali",
        ".method public native checkUpdate()V", """
            .method public checkUpdate()V
                .registers 1

                return-void
            .end method
        """),
)

internal fun crashReportEdits(): List<MethodEdit> = listOf(
    MethodEdit("com/primemods/module/CrashHandler.smali",
        ".method public static native sendCrashToDeveloper(Ljava/lang/String;)V", """
            .method public static sendCrashToDeveloper(Ljava/lang/String;)V
                .registers 1

                return-void
            .end method
        """),
)

/** Instagram's own analytics upload path. These classes live in cores 0 and 1. */
internal fun analyticsCore0Edits(): List<MethodEdit> = listOf(
    MethodEdit("com/instagram/analytics/analytics2/IGAnalytics2SimpleUploader.smali",
        ".method public final HqE(LX/0oLZ;LX/0T6O;LX/09Oh;)V", """
            .method public final HqE(LX/0oLZ;LX/0T6O;LX/09Oh;)V
                .registers 4

                return-void
            .end method
        """),
    MethodEdit("com/instagram/analytics/analytics2/IgAnalytics2TaskBasedUploader.smali",
        ".method public final HqE(LX/0oLZ;LX/0T6O;LX/09Oh;)V", """
            .method public final HqE(LX/0oLZ;LX/0T6O;LX/09Oh;)V
                .registers 4

                return-void
            .end method
        """),
    MethodEdit("com/instagram/service/tigon/TigonUnexpectedErrorReporter.smali",
        ".method public final report(Ljava/lang/String;Ljava/lang/String;)V", """
            .method public final report(Ljava/lang/String;Ljava/lang/String;)V
                .registers 3

                return-void
            .end method
        """),
)

internal fun analyticsCore1Edits(): List<MethodEdit> = listOf(
    MethodEdit("com/instagram/analytics/uploadscheduler/AnalyticsUploadAlarmReceiver.smali",
        ".method public final onReceive(Landroid/content/Context;Landroid/content/Intent;)V", """
            .method public final onReceive(Landroid/content/Context;Landroid/content/Intent;)V
                .registers 3

                return-void
            .end method
        """),
)
