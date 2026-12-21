package com.kma.quiz_game.ui.screens.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kma.quiz_game.data.local.SettingsStore
import com.kma.quiz_game.data.remote.dto.DailyQuestsDto
import com.kma.quiz_game.data.remote.dto.CourseMonsterDto
import com.kma.quiz_game.data.remote.dto.LessonProgressDto
import com.kma.quiz_game.data.remote.dto.LessonProgressStatusDto
import com.kma.quiz_game.data.remote.dto.ReviewSummaryDto
import com.kma.quiz_game.data.remote.toUserMessage
import com.kma.quiz_game.data.repository.BattleRepository
import com.kma.quiz_game.data.repository.CourseTree
import com.kma.quiz_game.data.repository.GameRepository
import com.kma.quiz_game.data.repository.LearnRepository
import com.kma.quiz_game.data.repository.ProfileRepository
import com.kma.quiz_game.data.repository.QuestRepository
import com.kma.quiz_game.data.repository.ReviewRepository
import com.kma.quiz_game.ui.components.LessonNodeStatus
import com.kma.quiz_game.ui.components.LessonPathItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LearnViewModel(
    private val learnRepository: LearnRepository,
    private val battleRepository: BattleRepository,
    private val profileRepository: ProfileRepository,
    private val gameRepository: GameRepository,
    private val settingsStore: SettingsStore,
    private val questRepository: QuestRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    /** Số câu đến hạn ôn hôm nay, cho thẻ "Ôn tập hôm nay" trên lộ trình. */
    val reviewSummary: StateFlow<ReviewSummaryDto?> = reviewRepository.summary

    /**
     * Nhiệm vụ hôm nay cho cái banner trên lộ trình. Là flow riêng của nó chứ không phải một
     * trường của [uiState]: cái `combine` đó vốn đã tới giới hạn năm flow, và cái banner thì đổi
     * theo một nhịp khác -- sau một lần nhận thưởng, không phải sau một lần đồng bộ.
     */
    val quests: StateFlow<DailyQuestsDto?> = questRepository.today

    /** Cache trước: bất cứ thứ gì đã lưu từ lần chạy trước đều có trên màn hình trước khi một
     * request nào kịp đi ra. */
    private val tree: StateFlow<CourseTree?> = learnRepository.observeTree()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val progressByLesson = MutableStateFlow<Map<String, LessonProgressDto>>(emptyMap())

    /** Monster nào canh mỗi cửa ải, và những cửa ải nào đã bị hạ. Một request cho cả khoá học; một
     * map rỗng thì đơn giản là vẽ lộ trình như cũ, nên một lần PvE gián đoạn không bao giờ ẩn các lesson. */
    private val monstersByLesson = MutableStateFlow<Map<String, CourseMonsterDto>>(emptyMap())
    private val isSyncing = MutableStateFlow(true)
    private val errorMessage = MutableStateFlow<String?>(null)

    /** Ba flow mà bản thân lộ trình được dựng từ đó, gộp trước: `combine` chỉ có nạp chồng giữ
     * nguyên kiểu tới năm, và lộ trình thì xứng đáng phần dễ đọc của cái ngân sách đó. */
    private val path = combine(
        tree,
        progressByLesson,
        monstersByLesson,
        reviewRepository.openRemediations,
    ) { courseTree, progress, monsters, remediations ->
        courseTree?.let { toUnitUi(it, progress, monsters, remediations.keys) }.orEmpty() to (courseTree != null)
    }

    /**
     * Hai vị thế mà dải header đọc, gộp lại với nhau vì cùng cái lý do ngân sách đó.
     *
     * Chúng là hai endpoint riêng và không cái nào bao gồm cái kia: card tổng hợp mang theo level
     * và bậc CEFR đang hiện, còn game profile là thứ duy nhất biết liệu cái level đó có đang bị
     * *giữ* lại ở một mốc trần hay không.
     */
    private val standing = combine(
        profileRepository.selfProfile,
        gameRepository.profile,
    ) { card, game -> card to game }

    val uiState: StateFlow<LearnUiState> = combine(
        path,
        isSyncing,
        errorMessage,
        // Level và bậc của dải header. Dùng chung với tab profile qua các repository, nên một level
        // kiếm được giữa phiên sẽ hiện ra ở đây mà màn hình này không phải hỏi lại.
        standing,
        // Thứ năm và là cuối: nạp chồng giữ nguyên kiểu của `combine` dừng ở năm, và đây là cái rẻ
        // nhất trong số đó -- một boolean lấy từ DataStore, mà đó cũng là thứ việc đóng hộp thoại ghi vào.
        settingsStore.hasSeenLearnIntro,
    ) { (units, hasTree), syncing, error, (card, game), introSeen ->
        LearnUiState(
            isLoading = !hasTree && syncing,
            isSyncing = syncing,
            units = units,
            energy = game?.energy,
            level = card?.level,
            cefr = card?.cefr.orEmpty(),
            dayStreak = card?.dayStreak ?: 0,
            pendingBenchmarkLevel = game?.pendingBenchmarkLevel,
            showIntro = !introSeen && hasTree,
            errorMessage = error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LearnUiState())

    /**
     * Lời giải thích một lần cho header đã được đọc.
     *
     * Ghi vào store chứ không vào state cục bộ: chính cái flow ở trên mới là thứ xoá hộp thoại đó,
     * nên có đúng một nguồn chân lý và một màn hình thứ hai không thể bất đồng với nó.
     */
    fun dismissIntro() {
        viewModelScope.launch { settingsStore.markLearnIntroSeen() }
    }

    /**
     * Kiểm tra lại lộ trình đang cache và tải lại tiến độ.
     *
     * Gọi mỗi lần màn hình vào composition -- kể cả trên đường về từ một lesson, mà đó là thứ giữ
     * cho các dấu hoàn thành/đang học là mới. Rẻ: một lộ trình không đổi chỉ tốn một lần 304, và
     * tiến độ là một request phủ cả khoá học.
     */
    fun sync() {
        viewModelScope.launch {
            isSyncing.value = true
            // Cố gắng hết sức, như cái bản đồ monster bên dưới: lộ trình vẽ ra vẫn tốt khi không
            // có một cái chip level.
            profileRepository.refreshSelfProfile()
            // Nguồn duy nhất của `pendingBenchmarkLevel`, và nó đổi ngay khi một bài thi được vượt
            // qua -- nên cái banner tự hết trên đường về từ một bài thi mà không cần tải lại tay.
            gameRepository.refreshProfile()
            // Cũng cố gắng hết sức: một battle vừa xong có thể đã dịch một nhiệm vụ, và cái banner
            // là chỗ đầu tiên người học rơi vào sau đó.
            questRepository.refresh()
            // Cũng cố gắng hết sức: các bài đang chờ sửa lỗi và số câu đến hạn ôn.
            reviewRepository.refresh()
            val result = learnRepository.refreshTree()
            errorMessage.value = result.exceptionOrNull()?.toUserMessage()
            // Kể cả một lần làm mới thất bại thì cái cây trong cache vẫn còn, và nó vẫn gọi tên khoá học.
            val courseId = result.getOrNull() ?: tree.value?.courseId
            if (courseId != null) {
                progressByLesson.value = learnRepository.loadProgress(courseId)
                // Cố gắng hết sức: lộ trình vẫn vẽ được mà không có nó, nên một thất bại ở đây
                // không phải một lỗi mà người học phải thấy.
                battleRepository.courseMonsters(courseId).onSuccess { map ->
                    monstersByLesson.value = map.lessons.associateBy { it.lessonId }
                }
            }
            isSyncing.value = false
        }
    }
}

/**
 * Đi qua cả khoá học theo thứ tự lộ trình, không phải theo từng unit. Một lesson COMPLETED thì là
 * COMPLETE; một lesson không phải thế thì là ACTIVE khi nó mở đầu lộ trình hoặc khi lesson trước nó
 * đã hoàn thành, còn lại thì LOCKED.
 *
 * Xét mỗi lesson theo cái đứng trước nó, chứ không khoá mọi thứ sau khoảng trống đầu tiên, chính
 * là thứ cho phép dệt các unit mới vào lộ trình: một người học đã đi qua điểm mà chúng rơi vào sẽ
 * thấy lesson mở đầu của mình là ACTIVE, và mọi lesson họ đã xong ở xa hơn thì vẫn COMPLETE chứ
 * không biến mất sau một cái ổ khoá.
 */
internal fun toUnitUi(
    tree: CourseTree,
    progress: Map<String, LessonProgressDto>,
    monsters: Map<String, CourseMonsterDto>,
    remediations: Set<String> = emptySet(),
): List<UnitUi> {
    var previousCompleted = true
    return tree.units.map { unit ->
        val lessonItems = unit.lessons.map { lesson ->
            val completed = progress[lesson.id]?.status == LessonProgressStatusDto.COMPLETED
            val status = when {
                completed -> LessonNodeStatus.COMPLETE
                // Quái đã gục nhưng còn câu sai chưa sửa: bài chưa xong, bài sau vẫn khoá.
                lesson.id in remediations -> LessonNodeStatus.NEEDS_REVIEW
                previousCompleted -> LessonNodeStatus.ACTIVE
                else -> LessonNodeStatus.LOCKED
            }
            previousCompleted = completed
            val monster = monsters[lesson.id]
            LessonPathItem(
                id = lesson.id,
                title = lesson.title,
                status = status,
                monsterArtCode = monster?.artCode,
                isBoss = monster?.isBoss == true,
                cleared = monster?.cleared == true,
            )
        }
        UnitUi(unit.id, unit.title, unit.description, lessonItems)
    }
}
