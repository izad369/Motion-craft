package com.example.data

import com.example.model.SceneProject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Native MotionCraft (.mcn) binary project archive format:
 *
 * Outer Container Header:
 * - Magic (4 bytes): "MCN1"
 * - Format Version (2 bytes, big-endian uint16): 1
 * - Flags (2 bytes, uint16):
 *     bit 0 (0x0001): PASSWORD_ENCRYPTED (AES-256-GCM via PBKDF2WithHmacSHA256)
 *     bit 1 (0x0002): HAS_SHA256_CHECKSUM
 * - SHA-256 Digest (32 bytes): checksum over uncompressed/decrypted compressed payload
 * - If PASSWORD_ENCRYPTED:
 *     - Salt (16 bytes)
 *     - GCM IV (12 bytes)
 *     - AES/GCM/NoPadding ciphertext + 128-bit auth tag
 * - Else:
 *     - Compressed inner payload bytes
 *
 * Inner Compressed Payload (GZIP):
 * - Inner Magic (4 bytes): "MCNA"
 * - Entry Count (4 bytes, int32)
 * - Entries: [pathLen: uint16][utf8Path][dataLen: int32][bytes]
 *   Paths include "project.json", "thumbnail.png", "assets/...", "audio/...", "custom_stickers/..."
 */
object McnArchiveCodec {

  const val MAGIC = "MCN1"
  private const val INNER_MAGIC = "MCNA"
  const val CURRENT_VERSION = 1

  const val FLAG_ENCRYPTED = 0x0001
  const val FLAG_HAS_SHA256 = 0x0002

  private const val SALT_LEN = 16
  private const val IV_LEN = 12
  private const val GCM_TAG_BITS = 128
  private const val PBKDF2_ITERATIONS = 65_536
  private const val MAX_ENTRY_BYTES = 256 * 1024 * 1024 // 256MB guard
  private const val MAX_ENTRIES = 4096

  data class McnProjectPayload(
    val project: SceneProject,
    val assets: Map<String, ByteArray> = emptyMap(),
    val audioFiles: Map<String, ByteArray> = emptyMap(),
    val customStickers: Map<String, ByteArray> = emptyMap(),
    val thumbnailBytes: ByteArray? = null,
    val formatVersion: Int = CURRENT_VERSION,
    val wasEncrypted: Boolean = false,
  )

  sealed interface McnHeaderInspection {
    data class Valid(val version: Int, val isEncrypted: Boolean) : McnHeaderInspection
    data class UnsupportedVersion(val version: Int) : McnHeaderInspection
    data class Corrupted(val reason: String) : McnHeaderInspection
  }

  sealed interface McnDecodeResult {
    data class Success(val payload: McnProjectPayload) : McnDecodeResult
    data object PasswordRequired : McnDecodeResult
    data object WrongPassword : McnDecodeResult
    data class UnsupportedVersion(val version: Int) : McnDecodeResult
    data class Corrupted(val reason: String) : McnDecodeResult
  }

  fun encode(
    project: SceneProject,
    assets: Map<String, ByteArray> = emptyMap(),
    audioFiles: Map<String, ByteArray> = emptyMap(),
    customStickers: Map<String, ByteArray> = emptyMap(),
    thumbnailBytes: ByteArray? = null,
    password: String? = null,
  ): ByteArray {
    val entries = linkedMapOf<String, ByteArray>()
    val jsonBytes = MotionCraftSerializer.projectToJson(project).toByteArray(Charsets.UTF_8)
    entries["project.json"] = jsonBytes
    if (thumbnailBytes != null && thumbnailBytes.isNotEmpty()) {
      entries["thumbnail.png"] = thumbnailBytes
    }
    assets.forEach { (name, bytes) ->
      val safe = sanitizeEntryName(name)
      if (safe != null) entries["assets/$safe"] = bytes
    }
    audioFiles.forEach { (name, bytes) ->
      val safe = sanitizeEntryName(name)
      if (safe != null) entries["audio/$safe"] = bytes
    }
    customStickers.forEach { (name, bytes) ->
      val safe = sanitizeEntryName(name)
      if (safe != null) entries["custom_stickers/$safe"] = bytes
    }

    val rawArchive = buildInnerArchive(entries)
    val gzippedPayload = gzipCompress(rawArchive)
    val checksum = sha256(gzippedPayload)

    val cleanPassword = password?.takeIf { it.isNotEmpty() }
    val flags = FLAG_HAS_SHA256 or (if (cleanPassword != null) FLAG_ENCRYPTED else 0)

    val baos = ByteArrayOutputStream(64 + gzippedPayload.size)
    DataOutputStream(baos).use { dos ->
      dos.write(MAGIC.toByteArray(Charsets.US_ASCII))
      dos.writeShort(CURRENT_VERSION)
      dos.writeShort(flags)
      dos.write(checksum)

      if (cleanPassword != null) {
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveAesKey(cleanPassword, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(gzippedPayload)
        dos.write(salt)
        dos.write(iv)
        dos.write(cipherBytes)
      } else {
        dos.write(gzippedPayload)
      }
      dos.flush()
    }
    return baos.toByteArray()
  }

  fun inspectHeader(bytes: ByteArray): McnHeaderInspection {
    if (bytes.size < 8) {
      return McnHeaderInspection.Corrupted("File is too small to be a valid .mcn archive.")
    }
    val magic = String(bytes, 0, 4, Charsets.US_ASCII)
    if (magic != MAGIC) {
      return McnHeaderInspection.Corrupted("Invalid .mcn file signature.")
    }
    val dis = DataInputStream(ByteArrayInputStream(bytes, 4, bytes.size - 4))
    val version = dis.readUnsignedShort()
    val flags = dis.readUnsignedShort()
    if (version == 0 || version > CURRENT_VERSION) {
      return McnHeaderInspection.UnsupportedVersion(version)
    }
    val isEncrypted = (flags and FLAG_ENCRYPTED) != 0
    return McnHeaderInspection.Valid(version = version, isEncrypted = isEncrypted)
  }

  fun decode(
    bytes: ByteArray,
    password: String? = null,
  ): McnDecodeResult {
    return try {
      if (bytes.size < 40) {
        return McnDecodeResult.Corrupted("Truncated .mcn header.")
      }
      val magic = String(bytes, 0, 4, Charsets.US_ASCII)
      if (magic != MAGIC) {
        return McnDecodeResult.Corrupted("Not a valid .mcn project file.")
      }

      val dis = DataInputStream(ByteArrayInputStream(bytes, 4, bytes.size - 4))
      val version = dis.readUnsignedShort()
      if (version == 0 || version > CURRENT_VERSION) {
        return McnDecodeResult.UnsupportedVersion(version)
      }
      val flags = dis.readUnsignedShort()
      val hasChecksum = (flags and FLAG_HAS_SHA256) != 0
      val isEncrypted = (flags and FLAG_ENCRYPTED) != 0

      val expectedHash = ByteArray(32)
      dis.readFully(expectedHash)

      val gzippedPayload = if (isEncrypted) {
        val cleanPwd = password?.takeIf { it.isNotEmpty() }
          ?: return McnDecodeResult.PasswordRequired
        if (dis.available() < SALT_LEN + IV_LEN + 16) {
          return McnDecodeResult.Corrupted("Truncated encrypted .mcn block.")
        }
        val salt = ByteArray(SALT_LEN).also { dis.readFully(it) }
        val iv = ByteArray(IV_LEN).also { dis.readFully(it) }
        val cipherBytes = dis.readBytes()
        val key = deriveAesKey(cleanPwd, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        try {
          cipher.doFinal(cipherBytes)
        } catch (_: AEADBadTagException) {
          return McnDecodeResult.WrongPassword
        }
      } else {
        dis.readBytes()
      }

      if (hasChecksum) {
        val actualHash = sha256(gzippedPayload)
        if (!actualHash.contentEquals(expectedHash)) {
          return McnDecodeResult.Corrupted("Checksum verification failed (file may be corrupted).")
        }
      }

      val innerRaw = gzipDecompress(gzippedPayload)
      val entries = parseInnerArchive(innerRaw)
      val jsonBytes = entries["project.json"]
        ?: return McnDecodeResult.Corrupted("Missing project.json manifest inside .mcn archive.")
      val project = MotionCraftSerializer.projectFromJson(String(jsonBytes, Charsets.UTF_8))
        ?: return McnDecodeResult.Corrupted("Invalid JSON project definition inside .mcn archive.")

      val assets = linkedMapOf<String, ByteArray>()
      val audioFiles = linkedMapOf<String, ByteArray>()
      val customStickers = linkedMapOf<String, ByteArray>()
      var thumbBytes: ByteArray? = null

      entries.forEach { (path, data) ->
        when {
          path == "thumbnail.png" -> thumbBytes = data
          path.startsWith("assets/") -> {
            sanitizeEntryName(path.removePrefix("assets/"))?.let { assets[it] = data }
          }
          path.startsWith("audio/") -> {
            sanitizeEntryName(path.removePrefix("audio/"))?.let { audioFiles[it] = data }
          }
          path.startsWith("custom_stickers/") -> {
            sanitizeEntryName(path.removePrefix("custom_stickers/"))?.let { customStickers[it] = data }
          }
        }
      }

      McnDecodeResult.Success(
        McnProjectPayload(
          project = project,
          assets = assets,
          audioFiles = audioFiles,
          customStickers = customStickers,
          thumbnailBytes = thumbBytes,
          formatVersion = version,
          wasEncrypted = isEncrypted,
        )
      )
    } catch (_: EOFException) {
      McnDecodeResult.Corrupted("Unexpected end of .mcn file.")
    } catch (t: Throwable) {
      McnDecodeResult.Corrupted(t.message ?: "Unable to decode .mcn archive.")
    }
  }

  private fun buildInnerArchive(entries: Map<String, ByteArray>): ByteArray {
    val baos = ByteArrayOutputStream()
    DataOutputStream(baos).use { dos ->
      dos.write(INNER_MAGIC.toByteArray(Charsets.US_ASCII))
      dos.writeInt(entries.size)
      for ((path, data) in entries) {
        val pathBytes = path.toByteArray(Charsets.UTF_8)
        require(pathBytes.size <= 65535) { "Entry path too long" }
        dos.writeShort(pathBytes.size)
        dos.write(pathBytes)
        dos.writeInt(data.size)
        dos.write(data)
      }
      dos.flush()
    }
    return baos.toByteArray()
  }

  private fun parseInnerArchive(raw: ByteArray): Map<String, ByteArray> {
    if (raw.size < 8) error("Invalid inner archive size.")
    val magic = String(raw, 0, 4, Charsets.US_ASCII)
    if (magic != INNER_MAGIC) error("Invalid inner .mcn archive magic.")

    val dis = DataInputStream(ByteArrayInputStream(raw, 4, raw.size - 4))
    val count = dis.readInt()
    if (count < 0 || count > MAX_ENTRIES) error("Invalid entry count: $count")

    val out = linkedMapOf<String, ByteArray>()
    repeat(count) {
      val pathLen = dis.readUnsignedShort()
      if (pathLen <= 0 || pathLen > 4096) error("Invalid entry path length.")
      val pathBytes = ByteArray(pathLen).also { dis.readFully(it) }
      val path = String(pathBytes, Charsets.UTF_8)
      val dataLen = dis.readInt()
      if (dataLen < 0 || dataLen > MAX_ENTRY_BYTES) error("Invalid entry byte length.")
      val data = ByteArray(dataLen).also { dis.readFully(it) }
      out[path] = data
    }
    return out
  }

  private fun sanitizeEntryName(name: String): String? {
    val clean = name.replace('\\', '/').substringAfterLast('/')
    if (clean.isBlank() || clean == "." || clean == ".." || clean.contains("..")) return null
    return clean
  }

  private fun gzipCompress(data: ByteArray): ByteArray {
    val baos = ByteArrayOutputStream(maxOf(256, data.size / 2))
    GZIPOutputStream(baos).use { gz -> gz.write(data) }
    return baos.toByteArray()
  }

  private fun gzipDecompress(data: ByteArray): ByteArray {
    val bis = ByteArrayInputStream(data)
    GZIPInputStream(bis).use { gz -> return gz.readBytes() }
  }

  private fun sha256(data: ByteArray): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(data)

  private fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
    val keyBytes = factory.generateSecret(spec).encoded
    spec.clearPassword()
    return SecretKeySpec(keyBytes, "AES")
  }
}
