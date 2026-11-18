package com.kma.quiz_game.data.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/*
 * Speech-to-text: biến tiếng người học nói thành chữ để gửi đi như một câu chat.
 *
 * Việc nhận dạng không xảy ra ở đây. Nó do dịch vụ nhận dạng của chính điện thoại làm (trên phần
 * lớn máy là Google, chạy trên mây), nên file này chỉ là một lớp bọc quanh [SpeechRecognizer]:
 * dựng nó, bày các callback của nó ra thành một luồng sự kiện, và dịch các mã lỗi của nó thành
 * những câu tiếng Việt mà người học đọc được.
 *
 * Audio không bao giờ rời khỏi lớp này và không bao giờ tới server của app: thứ đi lên mạng là
 * đoạn chữ cuối cùng, y như một câu gõ tay -- xem `ConversationChatViewModel.onListenEvent`.
 *
 * Vì sao là một interface chứ không phải một class: một lượt nghe cần micro thật, dịch vụ nhận
 * dạng thật và main thread thật, nên nếu view model gọi thẳng [SpeechRecognizer] thì phần logic
 * đáng kiểm thử nhất -- câu nói ra biến thành một câu chat ra sao -- sẽ chỉ test được trên máy thật.
 */

/** Một lượt nghe báo về những gì. Mọi lượt đã bắt đầu đều kết thúc ở [Final] hoặc [Failed]. */
sealed interface ListenEvent {
    /** Dịch vụ đã mở micro và bắt đầu nghe. Dùng để biết lúc nào thật sự an toàn mà nói. */
    data object Ready : ListenEvent

    /** Độ to, 0..1, để vẽ cái vòng quanh micro. */
    data class Level(val value: Float) : ListenEvent

    /**
     * Phần nghe được tới lúc này, còn có thể thay đổi.
     *
     * Chỉ để hiện ra trong bong bóng "đang nghe" -- không bao giờ gửi đi. Dịch vụ vẫn còn đang
     * đoán, và nó thường xuyên viết lại cả câu khi nghe thêm được vài từ nữa.
     */
    data class Partial(val text: String) : ListenEvent

    /**
     * Đoạn chữ đã chốt. Đây là thứ duy nhất được gửi đi.
     *
     * Có thể rỗng: người học bấm micro rồi không nói gì. Phía gọi phải coi đó là một lượt không có
     * gì chứ không phải một câu trả lời rỗng.
     */
    data class Final(val text: String) : ListenEvent

    /** Lượt nghe kết thúc mà không có chữ nào. Không còn [Final] nào theo sau. */
    data class Failed(val error: ListenError) : ListenEvent
}

/**
 * Vì sao một lượt nghe không ra được chữ, kèm theo câu nói với người học.
 *
 * Mang luôn phần chữ ở đây chứ không để màn hình tự dịch, vì mỗi nguyên nhân cần một lời khuyên
 * khác nhau: hết mạng thì gõ tay, thiếu quyền thì vào cài đặt, không nghe rõ thì nói lại. Gộp tất
 * cả thành "không nhận được giọng nói" sẽ để người học mắc kẹt mà chẳng biết làm gì tiếp.
 *
 * Phần chữ của [SpeechRecognizer] là tiếng Anh và dành cho dev, nên không thứ gì ở đó lộ ra màn hình.
 */
enum class ListenError(val message: String) {
    NO_SPEECH("Chưa nghe rõ, bạn thử nói lại nhé."),
    NETWORK("Không kết nối được dịch vụ nhận giọng nói. Hãy kiểm tra mạng hoặc gõ câu trả lời."),
    PERMISSION("Ứng dụng cần quyền micro để nghe bạn nói."),
    BUSY("Micro đang bận, bạn thử lại sau giây lát."),
    LANGUAGE("Máy chưa hỗ trợ nhận giọng nói tiếng Anh. Bạn hãy gõ câu trả lời."),
    OTHER("Không nhận được giọng nói, bạn thử lại nhé."),
}

/**
 * Gộp hơn chục mã lỗi của [SpeechRecognizer] về đúng sáu nguyên nhân mà người học làm được gì đó với.
 *
 * Nhiều mã khác nhau nhưng cùng một lời khuyên thì được gộp: `NO_MATCH` và `SPEECH_TIMEOUT` đều là
 * "nói lại đi", còn bốn mã mạng/server đều là "kiểm tra mạng hoặc gõ tay". Nhánh `else` không phải
 * chỗ bỏ sót mà là chủ ý: Android có thể thêm mã mới ở bản sau, và một mã lạ thì vẫn phải ra một
 * câu đọc được chứ không được làm sập một cuộc hội thoại.
 */
fun listenErrorFor(code: Int): ListenError = when (code) {
    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ListenError.NO_SPEECH
    SpeechRecognizer.ERROR_NETWORK,
    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
    SpeechRecognizer.ERROR_SERVER,
    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
    -> ListenError.NETWORK
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> ListenError.PERMISSION
    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_TOO_MANY_REQUESTS -> ListenError.BUSY
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> ListenError.LANGUAGE
    else -> ListenError.OTHER
}

/** Biến tiếng nói thành chữ. Là một interface để view model của màn chat test được mà không cần micro. */
interface SpeechListener {
    /** False khi máy không có dịch vụ nhận dạng nào -- lúc đó nút micro không được hiện ra. */
    val isAvailable: Boolean

    /** Mọi thứ nghe được, dùng chung cho mọi lượt nghe. Là `SharedFlow` chứ không `StateFlow`:
     * đây là những chuyện xảy ra rồi qua, mà một trạng thái thì không diễn tả được điều đó. */
    val events: SharedFlow<ListenEvent>

    /**
     * Mở một lượt nghe. Mặc định `en-US` vì người học đang luyện tiếng Anh, không phải vì đó là
     * ngôn ngữ của máy -- để mặc thì dịch vụ nghe theo ngôn ngữ hệ thống và sẽ phiên âm tiếng Anh
     * thành những từ tiếng Việt na ná.
     *
     * Gọi lại khi đang nghe thì bỏ lượt cũ và bắt đầu lại từ đầu.
     */
    fun start(languageTag: String = "en-US")

    /** Ngừng nghe và giữ lại những gì đã nghe được: vẫn còn một [ListenEvent.Final] theo sau. */
    fun stop()

    /** Ngừng nghe và ném đi những gì đã nghe được. Không có gì theo sau. */
    fun cancel()

    /** Trả lại micro và dẹp dịch vụ nhận dạng. Phải gọi khi màn hình mất hẳn, không thì phần tài
     * nguyên native của nó còn nằm lại sau khi chẳng ai còn nghe nữa. */
    fun release()
}

/**
 * [SpeechListener] dựng trên chính dịch vụ nhận dạng của điện thoại. Phải dùng từ main thread, vì
 * đó là nơi `SpeechRecognizer` khăng khăng đòi được tạo ra và được gọi.
 */
class AndroidSpeechListener(context: Context) : SpeechListener {

    private val appContext = context.applicationContext

    // Đọc đúng một lần: có hay không một dịch vụ nhận dạng là thuộc tính của máy, không đổi giữa
    // các lượt nghe.
    override val isAvailable: Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    // Bộ đệm rộng và `tryEmit`, vì các callback bên dưới chạy trên main thread và không được phép
    // chờ: một `emit` có thể suspend ở đó sẽ chặn chính cái luồng vẽ ra bong bóng "đang nghe".
    // 32 là dư cho các mốc thật (Ready/Partial/Final) -- thứ dồn dập và bỏ được là các frame
    // [ListenEvent.Level], mà bỏ một frame độ to thì chỉ làm cái vòng quanh micro bớt mượt một nhịp.
    private val _events = MutableSharedFlow<ListenEvent>(
        extraBufferCapacity = 32,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val events: SharedFlow<ListenEvent> = _events.asSharedFlow()

    // Dựng ở lượt nghe đầu tiên chứ không dựng sẵn: tạo nó là đánh thức cả dịch vụ nhận dạng của
    // máy, mà phần lớn các cuộc hội thoại thì người học chỉ gõ.
    private var recognizer: SpeechRecognizer? = null

    // Một listener duy nhất, gắn một lần vào lúc dựng recognizer và dùng lại cho mọi lượt nghe.
    // Mọi hàm ở đây đều do hệ thống gọi trên main thread.
    private val callbacks = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _events.tryEmit(ListenEvent.Ready)
        }

        // Khoảng -2 dB khi im lặng cho tới 10 dB khi nói to.
        override fun onRmsChanged(rmsdB: Float) {
            _events.tryEmit(ListenEvent.Level(((rmsdB + 2f) / 12f).coerceIn(0f, 1f)))
        }

        // Kết quả tạm có thể về mà không có chữ nào; khi đó đừng phát gì cả, không thì bong bóng
        // "đang nghe" nhoáng thành trống rồi lại có chữ.
        override fun onPartialResults(partialResults: Bundle?) {
            firstResult(partialResults)?.let { _events.tryEmit(ListenEvent.Partial(it)) }
        }

        // Rỗng khi người học không nói gì. Vẫn phát ra một [ListenEvent.Final] -- lượt nghe đã
        // kết thúc, và phía gọi đang chờ đúng một tín hiệu để biết điều đó.
        override fun onResults(results: Bundle?) {
            _events.tryEmit(ListenEvent.Final(firstResult(results).orEmpty()))
        }

        override fun onError(error: Int) {
            _events.tryEmit(ListenEvent.Failed(listenErrorFor(error)))
        }

        // Những callback còn lại không mang thêm gì mà màn hình chưa biết: việc bắt đầu nói đã lộ
        // ra qua [ListenEvent.Level], việc kết thúc thì qua chính [ListenEvent.Final]. Phải hiện
        // thực vì [RecognitionListener] là một interface, không phải vì chúng có việc gì để làm.
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /**
     * Mở một lượt nghe mới, dựng recognizer nếu đây là lượt đầu.
     *
     * Máy không có dịch vụ nhận dạng thì báo [ListenError.LANGUAGE] chứ không throw: nút micro
     * không nên có mặt ở đó ngay từ đầu (xem [isAvailable]), nên nếu còn bấm được thì cứ trả lời
     * bằng một câu người học đọc được.
     */
    override fun start(languageTag: String) {
        if (!isAvailable) {
            _events.tryEmit(ListenEvent.Failed(ListenError.LANGUAGE))
            return
        }
        val active = recognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
            it.setRecognitionListener(callbacks)
            recognizer = it
        }
        // Dẹp mọi lượt còn sót trước khi mở lượt mới: `startListening` trên một recognizer đang
        // nghe thì bị dịch vụ trả về ERROR_RECOGNIZER_BUSY.
        active.cancel()
        active.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            },
        )
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        recognizer?.cancel()
    }

    override fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    /**
     * Phương án đầu tiên, tức là phương án duy nhất: lượt nghe đã xin `EXTRA_MAX_RESULTS = 1`.
     *
     * Dịch vụ có thể trả về nhiều phương án kèm điểm tin cậy, nhưng ở đây không có gì để chọn giữa
     * chúng -- người học sẽ thấy ngay câu của mình trong bong bóng chat và nói lại nếu sai.
     */
    private fun firstResult(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
}
