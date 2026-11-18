package com.kma.quiz_game.ui.screens.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Các luật cho phép nộp phản chiếu UserUpdate của backend (username 1-50, bio nhiều nhất 300). Làm
 * sai ở đây thì tốn một lượt đi về và một lỗi 422 mà người dùng chẳng làm gì được.
 */
class ProfileUiStateTest {
    private fun state(
        username: String = "Player",
        bio: String = "Learning Vietnamese",
        draftUsername: String = "Player",
        draftBio: String = "Learning Vietnamese",
        isSaving: Boolean = false,
    ) = ProfileUiState(
        username = username,
        bio = bio,
        draftUsername = draftUsername,
        draftBio = draftBio,
        isSaving = isSaving,
    )

    @Test
    fun `an edited display name can be submitted`() {
        assertTrue(state(draftUsername = "Renamed").canSubmit)
    }

    @Test
    fun `an edited bio can be submitted`() {
        assertTrue(state(draftBio = "Something new").canSubmit)
    }

    @Test
    fun `an untouched form cannot be submitted`() {
        assertFalse(state().canSubmit)
    }

    @Test
    fun `surrounding whitespace alone is not a change`() {
        assertFalse(state(draftUsername = "  Player  ").hasChanges)
    }

    @Test
    fun `a display name longer than the backend allows cannot be submitted`() {
        assertFalse(state(draftUsername = "n".repeat(51)).canSubmit)
    }

    @Test
    fun `a display name of exactly the maximum length can be submitted`() {
        assertTrue(state(draftUsername = "n".repeat(50)).canSubmit)
    }

    @Test
    fun `a bio longer than the backend allows cannot be submitted`() {
        assertFalse(state(draftBio = "b".repeat(301)).canSubmit)
    }

    @Test
    fun `a bio of exactly the maximum length can be submitted`() {
        assertTrue(state(draftBio = "b".repeat(300)).canSubmit)
    }

    @Test
    fun `clearing the bio is a legitimate edit`() {
        assertTrue(state(draftBio = "").canSubmit)
    }

    @Test
    fun `a display name that is already set cannot be blanked`() {
        // Backend từ chối thẳng một username để trống, nên cái nút phải tiếp tục bị vô hiệu chứ
        // không gửi đi một lần sửa rồi về thành lỗi 422.
        assertFalse(state(draftUsername = "   ").canSubmit)
    }

    @Test
    fun `an account that never had a display name may leave it empty`() {
        assertTrue(state(username = "", draftUsername = "", draftBio = "New bio").canSubmit)
    }

    @Test
    fun `a save already in flight cannot be submitted again`() {
        assertFalse(state(draftUsername = "Renamed", isSaving = true).canSubmit)
    }

    @Test
    fun `an account with no avatar reports none`() {
        assertFalse(ProfileUiState().hasAvatar)
        assertTrue(ProfileUiState(avatarUrl = "/api/v1/users/u/avatar?v=abc").hasAvatar)
    }

    @Test
    fun `a google picture is shown but cannot be removed`() {
        // Xoá nó sẽ ra 404: phía sau nó chẳng có file nào đã tải lên để mà xoá.
        val googleAvatar = ProfileUiState(avatarUrl = "https://lh3.googleusercontent.com/a/pic")

        assertTrue(googleAvatar.hasAvatar)
        assertFalse(googleAvatar.canRemoveAvatar)
    }

    @Test
    fun `an uploaded avatar can be removed unless an upload is in flight`() {
        val uploaded = ProfileUiState(
            avatarUrl = "/api/v1/users/u/avatar?v=abc",
            hasUploadedAvatar = true,
        )

        assertTrue(uploaded.canRemoveAvatar)
        assertFalse(uploaded.copy(isUploadingAvatar = true).canRemoveAvatar)
    }
}
