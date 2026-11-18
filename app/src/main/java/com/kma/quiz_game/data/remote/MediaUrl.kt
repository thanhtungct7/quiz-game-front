package com.kma.quiz_game.data.remote

import com.kma.quiz_game.BuildConfig
import java.net.URLEncoder
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * URL tải ảnh hoặc bản ghi âm của bài học, dựng từ đường dẫn mà một option của challenge lưu lại
 * (`vocab/images/01_0001.jpg`).
 *
 * Các file nằm trên Firebase Storage, nơi cả đường dẫn là một segment URL duy nhất -- các dấu
 * gạch chéo của nó được escape thành `%2F`, và `alt=media` là để xin file chứ không xin metadata.
 */
fun storageMediaUrl(path: String, baseUrl: String = BuildConfig.MEDIA_BASE_URL): String =
    baseUrl + URLEncoder.encode(path, Charsets.UTF_8) + "?alt=media"

/** Nơi các ảnh từ vựng nằm trong assets của app. */
const val BUNDLED_IMAGE_DIR = "vocab/images"

/**
 * Asset tương ứng với một đường dẫn ảnh đã lưu, hoặc null với đường dẫn mà app không đóng kèm:
 * `vocab/images/01_0001.jpg` -> `vocab/images/01_0001.webp`.
 *
 * Ảnh được mã hoá lại thành WebP khi đóng kèm (bằng scripts/export_vocab_images.py của backend,
 * mà `asset_path` trong đó phải khớp với chỗ này).
 */
fun bundledImageAsset(path: String): String? {
    if (!path.startsWith("$BUNDLED_IMAGE_DIR/")) return null
    return path.substringBeforeLast('.') + ".webp"
}

/**
 * Phân giải một URL avatar dựa trên host của API.
 *
 * Backend trả về hai dạng: một URL tuyệt đối `https://lh3.googleusercontent.com/...` cho tài
 * khoản đăng nhập bằng Google, và một đường dẫn trên API này cho avatar được tải lên. Cả hai đều
 * được xử lý bằng một lời gọi `resolve` -- một URL tuyệt đối thì phân giải ra chính nó -- điều đó
 * cũng có nghĩa là server không bao giờ phải biết nó đang được truy cập qua host nào, và IP LAN
 * trong [BuildConfig.API_BASE_URL] vẫn là chỗ duy nhất cần đổi.
 */
fun String.toAbsoluteMediaUrl(): String =
    BuildConfig.API_BASE_URL.toHttpUrlOrNull()?.resolve(this)?.toString() ?: this
