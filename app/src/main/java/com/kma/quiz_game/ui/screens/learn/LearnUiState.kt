package com.kma.quiz_game.ui.screens.learn

import com.kma.quiz_game.data.remote.dto.EnergyDto
import com.kma.quiz_game.ui.components.LessonPathItem

data class UnitUi(
    val id: String,
    val title: String,
    val description: String,
    val lessons: List<LessonPathItem>,
)

data class LearnUiState(
    /** Chỉ true khi chưa có gì để vẽ -- một lộ trình trong cache thì vẽ ra ngay. */
    val isLoading: Boolean = true,
    /** Một lần làm mới ở nền đang diễn ra trên một lộ trình đã vẽ xong. */
    val isSyncing: Boolean = false,
    val units: List<UnitUi> = emptyList(),
    /** Thanh năng lượng lấy từ game profile -- tài nguyên duy nhất mà server thực sự tiêu. Null
     * cho tới khi profile tới, nên header bỏ cái chip ra chứ không đoán. */
    val energy: EnergyDto? = null,
    /** Lấy từ profile tổng hợp. Null cho tới khi nó tới, nên header có thể bỏ cái chip ra chứ
     * không vẽ một level giữ tạm sẽ thấy rõ là đổi ngay sau đó một lát. */
    val level: Int? = null,
    val cefr: String = "",
    val dayStreak: Int = 0,
    /**
     * Chốt chặn năng lực đang giữ [level] lại, hoặc null khi không có gì giữ. Khác null chính là
     * thứ đặt cái banner Benchmark Exam lên trên lộ trình -- không có nó, một người học bị chặn sẽ
     * thấy thanh kinh nghiệm của mình đầy lên mà level thì không bao giờ nhích, với chẳng gì trên
     * màn hình nói vì sao.
     */
    val pendingBenchmarkLevel: Int? = null,
    /**
     * Có hiện lời giải thích một lần cho dải header hay không.
     *
     * Chỉ true với một người học chưa từng đóng nó *và* đã có một lộ trình trên màn hình: hộp thoại
     * đó giải thích các chip phía trên lộ trình, nên đặt nó lên một vòng xoay sẽ là giải thích một
     * thứ còn chưa được vẽ ra.
     */
    val showIntro: Boolean = false,
    val errorMessage: String? = null,
)
