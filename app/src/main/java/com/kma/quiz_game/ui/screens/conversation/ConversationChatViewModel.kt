package com.kma.quiz_game.ui.screens.conversation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.remote.dto.ConversationMessageDto
import com.kma.quiz_game.data.repository.ConversationRepository
import com.kma.quiz_game.data.speech.ListenError
import com.kma.quiz_game.data.speech.ListenEvent
import com.kma.quiz_game.data.speech.SpeakerState
import com.kma.quiz_game.data.speech.SpeechListener
import com.kma.quiz_game.data.speech.SpeechSpeaker
import com.kma.quiz_game.data.speech.speechRateFor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

/**
 * Một cuộc hội thoại luyện tập.
 *
 * Server lưu câu của người học trước khi nó đi hỏi AI một lời đáp, nên một lần gửi thất bại không
 * nói được là câu đó có tới hay không. Thay vì đoán, một lần thất bại sẽ đọc lại cuộc hội thoại:
 * một câu mà server đang giữ mà không có lời đáp thì chỉ có thể thử lại, còn một câu nó chưa bao
 * giờ nhận được thì về lại ô nhập. Chỉ khi hoàn toàn không tới được server thì câu đó mới được giữ
 * ở đây dưới dạng chưa gửi.
 *
 * Các câu của AI được đọc thành tiếng khi chúng tới, và người học có thể đáp bằng giọng nói: thứ
 * mà bộ nhận dạng nghe được thì được gửi y như một câu gõ tay. Server thì chỉ bao giờ thấy chữ.
 */
class ConversationChatViewModel(
    private val sessionId: String,
    private val repository: ConversationRepository,
    private val speaker: SpeechSpeaker,
    private val listener: SpeechListener,
    private val voicePreference: VoicePreference,
) : ViewModel() {

    /** AI có nói hay không, nhớ qua các cuộc hội thoại. */
    /**
     * Là một interface ở đây chứ không gọi thẳng `SettingsStore`, để view model không phải biết
     * tới DataStore -- đó cũng là thứ cho phép test phần giọng nói bằng một giá trị dựng tay.
     *
     * Lựa chọn này sống lâu hơn một cuộc hội thoại: tắt tiếng ở chỗ cần yên lặng thì phải tắt luôn
     * cho tới khi người học tự bật lại, chứ không phải bật lại ở màn hình kế tiếp.
     */
    interface VoicePreference {
        val voiceOn: Flow<Boolean>
        suspend fun setVoiceOn(on: Boolean)
    }

    private val _uiState = MutableStateFlow(ConversationChatUiState())
    val uiState: StateFlow<ConversationChatUiState> = _uiState.asStateFlow()

    private var localIds = 0
    private var openingChecked = false

    init {
        _uiState.update { it.withVoice { copy(micAvailable = listener.isAvailable) } }
        viewModelScope.launch {
            // Theo store chứ không theo lần bấm: cùng một lựa chọn cũng được đọc ở chỗ khác, nên
            // một nguồn chân lý duy nhất. Tắt tiếng thì im ngay, không chờ câu đang đọc kết thúc.
            voicePreference.voiceOn.collect { on ->
                _uiState.update { it.withVoice { copy(voiceOn = on) } }
                if (!on) speaker.stop()
            }
        }
        viewModelScope.launch {
            // Engine khởi tạo bất đồng bộ, nên nút loa mọc ra muộn hơn màn hình một nhịp -- và
            // không bao giờ mọc ra trên một máy không có giọng tiếng Anh.
            speaker.state.collect { state ->
                _uiState.update { it.withVoice { copy(canSpeak = state == SpeakerState.READY) } }
            }
        }
        viewModelScope.launch {
            // Câu nào đang được đọc, để đúng bong bóng đó đổi icon loa thành icon dừng. Lấy từ
            // engine chứ không tự đặt lúc bấm: chỉ engine biết lúc nào câu đó thực sự đọc xong.
            speaker.speakingId.collect { id -> _uiState.update { it.withVoice { copy(speakingLineId = id) } } }
        }
        // Một collector duy nhất cho mọi lượt nghe: dịch vụ nhận dạng được dựng một lần rồi dùng
        // lại, nên chỗ này không gắn/tháo theo từng lượt.
        viewModelScope.launch { listener.events.collect(::onListenEvent) }
        load()
    }

    fun load() {
        _uiState.update { it.copy(isLoading = it.scenario == null, loadErrorMessage = null) }
        viewModelScope.launch {
            repository.get(sessionId)
                .onSuccess { detail ->
                    _uiState.update { it.withDetail(detail) }
                    speaker.setRate(speechRateFor(detail.cefr))
                    // Chỉ ở lần tải đầu tiên của một cuộc hội thoại vừa mới bắt đầu: một lần tải
                    // lại sau lỗi, hay một cuộc hội thoại mở lại từ lịch sử, thì không đọc lần nữa.
                    if (!openingChecked) {
                        openingChecked = true
                        _uiState.value.openingLine?.let { speakAloud(it.id, it.content) }
                    }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoading = false, loadErrorMessage = cause.toConversationMessage()) }
                }
        }
    }

    fun onInputChange(value: String) = _uiState.update { it.copy(input = value.take(MAX_MESSAGE_LENGTH)) }

    fun toggleBrief() = _uiState.update { it.copy(showBrief = !it.showBrief) }

    fun dismissError() = _uiState.update { it.copy(errorMessage = null) }

    fun send() {
        val state = _uiState.value
        if (!state.canSend) return
        sendLine(state.input.trim(), clearInput = true)
    }

    private fun sendLine(content: String, clearInput: Boolean) {
        val state = _uiState.value
        val localId = "local-${localIds++}"
        speaker.stop()
        _uiState.update {
            it.withLocalLine(content, localId).copy(
                input = if (clearInput) "" else it.input,
                isSending = true,
                errorMessage = null,
                showBrief = false,
            )
        }
        deliver(content, localId, turnsBefore = state.userTurns)
    }

    // --- giọng nói ------------------------------------------------------------------------------

    /** Phát một câu của AI, hoặc dừng nó nếu nó là câu đang phát. Vẫn chạy khi đang tắt tiếng: cú
     * bấm chính là lời xin phát. */
    fun toggleSpeak(lineId: String) {
        val state = _uiState.value
        if (state.voice.speakingLineId == lineId) {
            speaker.stop()
            return
        }
        val line = state.lines.firstOrNull { it.id == lineId } ?: return
        // Không bao giờ nói và nghe cùng lúc: micro sẽ nghe chính giọng của AI rồi gửi câu đó đi
        // như thể người học vừa nói ra. Huỷ chứ không dừng -- những gì nghe được tới giờ là của
        // một lượt mà người học đã bỏ giữa đường khi họ bấm vào loa.
        if (state.voice.isListening) cancelListening()
        speaker.speak(line.id, line.content)
    }

    /**
     * Bật/tắt việc AI tự đọc câu của nó.
     *
     * Chỉ chi phối phần *tự* đọc. Bấm vào loa của một bong bóng thì vẫn đọc dù đang tắt tiếng --
     * xem [toggleSpeak]: một cú bấm thẳng vào nút loa chính là lời xin phát, không phải một thiết lập.
     *
     * UI được đặt ngay tại đây rồi mới ghi xuống store, dù collector trong `init` cũng sẽ mang giá
     * trị đó về: một lần ghi DataStore mất vài khung hình, mà một cái switch nhấp nháy chậm hơn
     * ngón tay thì đọc ra như app bị kẹt.
     */
    fun toggleVoice() {
        val on = !_uiState.value.voice.voiceOn
        _uiState.update { it.withVoice { copy(voiceOn = on) } }
        if (!on) speaker.stop()
        viewModelScope.launch { voicePreference.setVoiceOn(on) }
    }

    /** Gọi khi quyền dùng micro đã được cấp. */
    fun startListening() {
        val state = _uiState.value
        if (state.voice.isListening || !state.canListen) return
        // Không thì micro sẽ nghe chính giọng của AI rồi gửi lại cái đó.
        speaker.stop()
        _uiState.update {
            it.copy(errorMessage = null, hints = null).withVoice { copy(isListening = true, partialText = "", level = 0f) }
        }
        listener.start()
    }

    /** Dừng sớm và gửi những gì đã nghe được tới giờ. */
    fun stopListening() {
        if (_uiState.value.voice.isListening) listener.stop()
    }

    /** Dừng và không gửi gì. */
    fun cancelListening() {
        if (!_uiState.value.voice.isListening) return
        listener.cancel()
        _uiState.update { it.withVoice { copy(isListening = false, partialText = "", level = 0f) } }
    }

    /** Từ chối quyền micro một lần. Chỉ là một dòng thông báo, không phải một lỗi phải đóng lại:
     * người học vẫn gõ được, và bấm micro lần nữa thì hệ thống lại hỏi. */
    fun onMicPermissionDenied() {
        _uiState.update { it.copy(errorMessage = ListenError.PERMISSION.message) }
    }

    /** Màn hình đã xuống nền: không gì nên tiếp tục nói hay nghe. */
    fun stopVoice() {
        cancelListening()
        speaker.stop()
    }

    /**
     * Mọi thứ dịch vụ nhận dạng báo về, dồn thành một chỗ.
     *
     * [ListenEvent.Partial] chỉ chảy vào bong bóng "đang nghe" và không bao giờ đi xa hơn; chỉ
     * [ListenEvent.Final] mới thành một câu chat. Đó là toàn bộ sự phân biệt mà hàm này tồn tại để
     * giữ -- gửi theo kết quả tạm sẽ gửi đi những câu mà dịch vụ còn đang viết lại dở.
     */
    private fun onListenEvent(event: ListenEvent) {
        // Bất cứ thứ gì tới sau một lần huỷ đều thuộc về một lượt mà chẳng còn ai chờ.
        if (!_uiState.value.voice.isListening) return
        when (event) {
            // Micro đã mở, nhưng bong bóng "đang nghe" vốn đã lên từ lúc [startListening] --
            // chờ tới đây mới hiện nó ra sẽ để một quãng trống sau cú bấm.
            ListenEvent.Ready -> Unit
            is ListenEvent.Level -> _uiState.update { it.withVoice { copy(level = event.value) } }
            is ListenEvent.Partial -> _uiState.update { it.withVoice { copy(partialText = event.text) } }
            // Gửi ngay, không có bước xác nhận: cả màn hình này được dựng để người học *nói*
            // tiếng Anh, mà một bước "bạn có chắc không" sẽ biến mỗi câu nói thành một lần đọc
            // lại chữ của chính mình. Nói sai thì nói lại câu sau -- AI vẫn đang hội thoại.
            //
            // Cắt theo [MAX_MESSAGE_LENGTH] vì không có ô nhập nào chặn độ dài ở đây: người ta nói
            // dài hơn gõ, và server thì từ chối một câu quá hạn mức bằng lỗi 422.
            is ListenEvent.Final -> {
                _uiState.update { it.withVoice { copy(isListening = false, partialText = "", level = 0f) } }
                val content = event.text.trim().take(MAX_MESSAGE_LENGTH)
                val state = _uiState.value
                when {
                    // Bấm micro rồi không nói gì. Nói ra điều đó, chứ đừng gửi một câu rỗng --
                    // một lượt im lặng là chuyện thường, không phải một câu trả lời.
                    content.isEmpty() -> _uiState.update { it.copy(errorMessage = ListenError.NO_SPEECH.message) }
                    state.canType && !state.isSending -> sendLine(content, clearInput = false)
                }
            }
            is ListenEvent.Failed -> _uiState.update {
                it.copy(errorMessage = event.error.message)
                    .withVoice { copy(isListening = false, partialText = "", level = 0f) }
            }
        }
    }

    /** Đọc một câu của AI vừa mới xuất hiện, trừ khi người học đã tắt tiếng AI. */
    private fun speakAloud(id: String, text: String) {
        viewModelScope.launch {
            // Đọc từ store chứ không từ `uiState.voice.voiceOn`: bản trong UI mặc định là bật và
            // chỉ đúng sau khi collector trong `init` kịp chạy, mà câu mở đầu của AI thì thường
            // tới trước lúc đó -- nên lấy bản trong UI sẽ cất tiếng với cả người đã tắt tiếng.
            if (voicePreference.voiceOn.first()) speaker.speak(id, text)
        }
    }

    /** Mọi lời đáp mới của AI đều đi qua đây, nên chỉ có một chỗ quyết định khi nào thì cất tiếng. */
    private fun speakReply(reply: ConversationMessageDto) = speakAloud(reply.id, reply.content)

    /**
     * Thứ tự ở đây là có chủ ý: huỷ lượt nghe đang dở trước, rồi mới trả micro.
     *
     * Hai thiết bị này là tài nguyên của cả máy chứ không của màn hình -- một dịch vụ nhận dạng
     * không `release` sẽ giữ micro, và một engine đọc không `shutdown` sẽ giữ kết nối tới dịch vụ
     * đọc của hệ thống, cả hai đều sau khi chẳng còn ai nghe nữa.
     */
    override fun onCleared() {
        listener.cancel()
        listener.release()
        speaker.release()
    }

    /** Lấy lời đáp cho câu đang mắc, mà trước đó phải tìm xem nó mắc ở đâu nếu chưa rõ. */
    fun retry() {
        val state = _uiState.value
        if (!state.needsRetry) return
        _uiState.update { it.copy(isSending = true, errorMessage = null) }
        viewModelScope.launch {
            val unsent = state.unsentContent
            if (unsent == null) {
                requestRetry()
                return@launch
            }
            repository.get(sessionId)
                .onSuccess { detail ->
                    val arrived = detail.userTurns > state.userTurns
                    val localId = state.lines.lastOrNull { it.isLocal }?.id
                    when {
                        arrived && detail.awaitingReply -> {
                            _uiState.update { it.withDetail(detail).copy(isSending = true) }
                            requestRetry()
                        }
                        // Nó đã tới và đã được đáp; chỉ có phần phản hồi là bị mất.
                        arrived -> _uiState.update { it.withDetail(detail).copy(isSending = false) }
                        else -> {
                            _uiState.update {
                                it.withDetail(detail).withLocalLine(unsent, localId ?: "local-${localIds++}")
                                    .copy(isSending = true)
                            }
                            deliver(unsent, _uiState.value.lines.last().id, turnsBefore = detail.userTurns)
                        }
                    }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isSending = false, errorMessage = cause.toConversationMessage()) }
                }
        }
    }

    /** Hiện hoặc ẩn phần tiếng Việt của một câu AI, tải nó ở lần đầu. */
    fun toggleTranslation(lineId: String) {
        val state = _uiState.value
        val line = state.lines.firstOrNull { it.id == lineId } ?: return
        if (line.isLocal || lineId in state.translatingIds) return
        when {
            lineId in state.shownTranslationIds ->
                _uiState.update { it.copy(shownTranslationIds = it.shownTranslationIds - lineId) }
            line.translationVi != null ->
                _uiState.update { it.copy(shownTranslationIds = it.shownTranslationIds + lineId) }
            else -> {
                _uiState.update { it.copy(translatingIds = it.translatingIds + lineId, errorMessage = null) }
                viewModelScope.launch {
                    repository.translate(sessionId, lineId)
                        .onSuccess { result ->
                            _uiState.update { it.withTranslation(lineId, result.translationVi) }
                        }
                        .onFailure { cause ->
                            _uiState.update {
                                it.copy(
                                    translatingIds = it.translatingIds - lineId,
                                    errorMessage = cause.toConversationMessage(),
                                )
                            }
                        }
                }
            }
        }
    }

    fun requestHints() {
        if (!_uiState.value.canAskHint) return
        _uiState.update { it.copy(isLoadingHints = true, errorMessage = null) }
        viewModelScope.launch {
            repository.hint(sessionId)
                .onSuccess { result -> _uiState.update { it.copy(isLoadingHints = false, hints = result.suggestions) } }
                .onFailure { cause ->
                    _uiState.update { it.copy(isLoadingHints = false, errorMessage = cause.toConversationMessage()) }
                    if (cause.isConflict()) load()
                }
        }
    }

    fun pickHint(text: String) = _uiState.update { it.copy(input = text.take(MAX_MESSAGE_LENGTH), hints = null) }

    fun dismissHints() = _uiState.update { it.copy(hints = null) }

    /** Từ thanh trên: khi cuộc hội thoại đã kết thúc thì vào thẳng phần nhận xét; trước đó thì hỏi trước. */
    fun onFinishClick() {
        val state = _uiState.value
        if (!state.canFinish) return
        if (state.isClosed) finish() else _uiState.update { it.copy(showFinishDialog = true) }
    }

    fun dismissFinishDialog() = _uiState.update { it.copy(showFinishDialog = false) }

    fun finish() {
        if (!_uiState.value.canFinish) return
        _uiState.update { it.copy(showFinishDialog = false, isFinishing = true, errorMessage = null) }
        viewModelScope.launch {
            repository.finish(sessionId)
                .onSuccess { detail ->
                    _uiState.update { it.withDetail(detail).copy(isFinishing = false, finishedSessionId = detail.id) }
                }
                .onFailure { cause ->
                    _uiState.update { it.copy(isFinishing = false, errorMessage = cause.toConversationMessage()) }
                }
        }
    }

    fun consumeFinished() = _uiState.update { it.copy(finishedSessionId = null) }

    private fun deliver(content: String, localId: String, turnsBefore: Int) {
        viewModelScope.launch {
            repository.send(sessionId, content)
                .onSuccess { turn ->
                    _uiState.update { it.withTurn(turn, localId).copy(isSending = false) }
                    speakReply(turn.assistantMessage)
                }
                .onFailure { cause -> recoverFromFailedSend(cause, content, turnsBefore) }
        }
    }

    private suspend fun recoverFromFailedSend(cause: Throwable, content: String, turnsBefore: Int) {
        val message = cause.toConversationMessage()
        repository.get(sessionId)
            .onSuccess { detail ->
                val arrived = detail.userTurns > turnsBefore
                _uiState.update {
                    it.withDetail(detail).copy(
                        isSending = false,
                        errorMessage = message,
                        // Chưa bao giờ tới được: hãy trả lại người học câu chữ của họ thay vì làm mất nó.
                        input = if (arrived) it.input else content,
                    )
                }
            }
            .onFailure {
                _uiState.update { it.copy(isSending = false, unsentContent = content, errorMessage = message) }
            }
    }

    private suspend fun requestRetry() {
        repository.retry(sessionId)
            .onSuccess { turn ->
                _uiState.update { it.withTurn(turn).copy(isSending = false) }
                speakReply(turn.assistantMessage)
            }
            .onFailure { cause ->
                _uiState.update { it.copy(isSending = false, errorMessage = cause.toConversationMessage()) }
                if (cause.isConflict()) load()
            }
    }
}

private fun Throwable.isConflict() = this is HttpException && code() == 409
