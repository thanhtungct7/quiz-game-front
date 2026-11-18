package com.kma.quiz_game.data.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/*
 * Text-to-speech: đọc thành tiếng các câu tiếng Anh của AI.
 *
 * Việc tổng hợp giọng nói không xảy ra ở đây. Nó do engine của chính điện thoại làm, nên file này
 * chỉ là một lớp bọc quanh [TextToSpeech] lo ba việc mà engine không lo: khởi tạo bất đồng bộ
 * (xem [SpeakerState]), ép về tiếng Anh Mỹ, và cho biết *câu nào* đang được đọc để màn hình đổi
 * icon loa thành icon dừng ở đúng bong bóng đó.
 *
 * App không gọi mạng và không tải file âm thanh nào về: nó giao cả đoạn chữ cho engine và engine tự
 * phát ra tiếng. Engine dùng giọng cài sẵn trong máy hay giọng trên mạng thì là chuyện của nó và
 * của bộ giọng người dùng đã cài -- app không biết và không chọn.
 *
 * Vì sao là một interface chứ không phải một class: một engine thật cần khởi tạo bất đồng bộ và
 * một thiết bị ra tiếng, nên nếu view model gọi thẳng [TextToSpeech] thì phần logic đáng kiểm thử
 * nhất -- câu nào được đọc, lúc nào, và lúc nào thì im -- sẽ chỉ test được trên máy thật.
 */

/**
 * Engine đã dùng được chưa.
 *
 * Ba trạng thái chứ không phải một cờ boolean, vì [TextToSpeech] khởi tạo bất đồng bộ: giữa lúc
 * dựng nó và lúc callback về, chưa ai biết máy này có đọc được tiếng Anh hay không.
 * [INITIALIZING] là khoảng đó -- khác với [UNAVAILABLE], vì một câu xin đọc trong lúc này thì
 * được giữ lại chờ chứ không bị bỏ (xem `pending`).
 */
enum class SpeakerState { INITIALIZING, READY, UNAVAILABLE }

/**
 * Đọc thành tiếng các câu tiếng Anh. Là một interface để view model của màn chat test được mà
 * không cần một engine giọng nói phía sau.
 */
interface SpeechSpeaker {
    /** Màn hình chỉ hiện nút loa khi engine đã [SpeakerState.READY]: một cái nút bấm vào không ra
     * tiếng thì tệ hơn là không có nút nào. */
    val state: StateFlow<SpeakerState>

    /** Id đã truyền vào [speak] của câu đang được đọc ngay lúc này, hoặc null khi đang im. */
    val speakingId: StateFlow<String?>

    /** Đọc [text], cắt ngang bất cứ thứ gì đang được đọc. */
    fun speak(id: String, text: String)

    /** Im ngay. Dùng khi người học bắt đầu nói (micro không được nghe chính giọng AI), khi họ tắt
     * tiếng, và khi màn hình xuống nền. */
    fun stop()

    /** Đổi tốc độ đọc. Có hiệu lực từ câu kế tiếp, không cắt câu đang đọc. Xem [speechRateFor]. */
    fun setRate(rate: Float)

    /** Dẹp engine. Phải gọi khi màn hình mất hẳn: một [TextToSpeech] không shutdown sẽ giữ kết nối
     * tới dịch vụ đọc của hệ thống sau khi chẳng còn ai nghe. */
    fun release()
}

/**
 * [SpeechSpeaker] dựng trên chính engine chuyển văn bản thành tiếng nói của điện thoại, luôn ở
 * tiếng Anh Mỹ: để mặc thì engine nói bằng ngôn ngữ của điện thoại, mà một giọng Việt đọc một câu
 * tiếng Anh thì còn tệ hơn là không có giọng nào.
 */
class AndroidSpeechSpeaker(context: Context) : SpeechSpeaker {

    private val _state = MutableStateFlow(SpeakerState.INITIALIZING)
    override val state: StateFlow<SpeakerState> = _state.asStateFlow()

    private val _speakingId = MutableStateFlow<String?>(null)
    override val speakingId: StateFlow<String?> = _speakingId.asStateFlow()

    // Mỗi lần phát có id riêng của nó, nên một tín hiệu "đã dừng" về muộn của một câu đã bị cắt
    // không thể xoá mất câu đã thay nó -- kể cả khi cả hai là cùng một bong bóng, phát hai lần.
    @Volatile private var currentUtterance: String? = null
    // Chỉ để đánh số cho mỗi lần phát một id khác nhau. Không dùng chính id của câu, vì nghe lại
    // cùng một bong bóng hai lần là hai lần phát và lần sau phải phân biệt được với lần trước.
    private var utterances = 0

    // Câu được xin đọc trong lúc engine còn đang khởi tạo. Giữ lại đúng một câu -- cái mới nhất --
    // rồi xả ra trong [onInit]: khi mở một cuộc hội thoại thì câu mở đầu của AI gần như luôn tới
    // trước khi engine sẵn sàng, và bỏ nó đi sẽ làm cuộc hội thoại mở ra trong im lặng.
    private var pending: Pair<String, String>? = null
    private var rate = 1f
    private var released = false

    private lateinit var tts: TextToSpeech

    init {
        // Engine có thể báo thất bại từ ngay trong constructor, trước khi `tts` được gán.
        tts = TextToSpeech(context.applicationContext) { status -> onInit(status) }
    }

    /**
     * Engine đã trả lời. Từ đây mới biết máy này có đọc được tiếng Anh hay không.
     *
     * Thất bại ở bất cứ bước nào cũng chỉ là [SpeakerState.UNAVAILABLE] chứ không throw: đọc thành
     * tiếng là phần thêm của cuộc hội thoại, và một máy không có giọng tiếng Anh thì vẫn phải chat
     * được bằng chữ.
     */
    private fun onInit(status: Int) {
        if (released) return
        if (status != TextToSpeech.SUCCESS || !::tts.isInitialized) {
            _state.value = SpeakerState.UNAVAILABLE
            return
        }
        // Phải đặt ngôn ngữ *trước* khi kiểm tra: `setLanguage` vừa là lệnh đặt vừa là câu trả lời
        // cho "máy có giọng này không". Thiếu dữ liệu giọng cũng tính là không dùng được -- engine
        // sẽ lùi về giọng hệ thống, mà một giọng Việt đọc câu tiếng Anh thì vô dụng với người học.
        val language = tts.setLanguage(Locale.US)
        if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = SpeakerState.UNAVAILABLE
            return
        }
        tts.setSpeechRate(rate)
        // Bốn đường ra của một lần phát -- xong, lỗi, lỗi (bản cũ), bị cắt -- đều về cùng một chỗ:
        // thứ màn hình cần biết chỉ là "câu này thôi đọc rồi", còn vì sao thì không đổi được gì.
        // Riêng `onStart` thì không dùng, vì [speakingId] đã được đặt ngay lúc gọi [speak].
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String) = Unit
            override fun onDone(utteranceId: String) = finished(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String) = finished(utteranceId)
            override fun onError(utteranceId: String, errorCode: Int) = finished(utteranceId)
            override fun onStop(utteranceId: String, interrupted: Boolean) = finished(utteranceId)
        })
        _state.value = SpeakerState.READY
        // Xả câu đã chờ. Đọc nó ra ở đây là lý do [SpeakerState.INITIALIZING] phải là một trạng
        // thái riêng chứ không gộp vào [SpeakerState.UNAVAILABLE].
        pending?.let { (id, text) -> speak(id, text) }
        pending = null
    }

    /**
     * Một lần phát đã kết thúc, dù vì lý do gì.
     *
     * Cái chốt canh theo id mới là toàn bộ phần đáng chú ý: cắt một câu để đọc câu khác sẽ làm
     * engine báo `onStop` cho câu *cũ*, và tín hiệu đó thường về sau khi câu mới đã bắt đầu. Không
     * so id thì nó sẽ xoá [speakingId] của câu mới, và icon dừng trên bong bóng đang đọc nhoáng về
     * lại thành icon loa.
     */
    private fun finished(utteranceId: String) {
        if (utteranceId == currentUtterance) {
            currentUtterance = null
            _speakingId.value = null
        }
    }

    /**
     * `QUEUE_FLUSH` chứ không `QUEUE_ADD`: ở đây mỗi lần chỉ có đúng một câu được đọc.
     *
     * Xếp hàng sẽ sai với cả hai lối tới được hàm này -- bấm loa ở một bong bóng khác là nói rằng
     * câu đó mới là câu muốn nghe, còn một lời đáp mới của AI thì lại càng không nên phải chờ câu
     * trước đọc xong.
     */
    override fun speak(id: String, text: String) {
        if (released || text.isBlank()) return
        when (_state.value) {
            SpeakerState.INITIALIZING -> pending = id to text
            SpeakerState.UNAVAILABLE -> Unit
            SpeakerState.READY -> {
                // Id của câu cộng với số thứ tự lần phát: id dùng cho [speakingId] (màn hình
                // biết bong bóng nào đang đọc), còn cả chuỗi thì dùng cho engine (xem [finished]).
                val utterance = "$id#${utterances++}"
                currentUtterance = utterance
                _speakingId.value = id
                // Một lần từ chối ngay tại chỗ thì không sinh ra callback nào, nên phải tự
                // đóng lại -- không thì màn hình ngồi mãi với icon dừng trên một câu chưa bao
                // giờ cất tiếng.
                if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utterance) != TextToSpeech.SUCCESS) {
                    finished(utterance)
                }
            }
        }
    }

    override fun stop() {
        pending = null
        currentUtterance = null
        _speakingId.value = null
        if (_state.value == SpeakerState.READY) tts.stop()
    }

    override fun setRate(rate: Float) {
        this.rate = rate
        if (_state.value == SpeakerState.READY) tts.setSpeechRate(rate)
    }

    /** Gọi nhiều lần vẫn an toàn, và sau đó mọi lời xin đọc đều bị bỏ: cùng một view model có thể
     * bị dẹp hai lần, mà `shutdown` một engine đã shutdown thì throw. */
    override fun release() {
        if (released) return
        released = true
        stop()
        if (::tts.isInitialized) tts.shutdown()
    }
}

/** Chậm hơn cho người mới: một người học A1 không theo được một câu đọc ở tốc độ đầy đủ. */
fun speechRateFor(cefr: String): Float = when (cefr.uppercase()) {
    "A1", "A2" -> 0.85f
    "B1" -> 0.95f
    else -> 1f
}
