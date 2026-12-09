package com.samsung.goalkeeper.domain

import kotlinx.serialization.Serializable

@Serializable
data class GoalDto(
    val id: String,
    val title: String,
    val description: String = "",
    val progress: GoalProgressDto = GoalProgressDto.Percent(0.0),
    val dueDateEpochMillis: Long? = null,
    val milestones: List<MilestoneDto> = emptyList(),
    val tags: List<String> = emptyList(),
    val notes: List<NoteDto> = emptyList(),
    val attachments: List<AttachmentDto> = emptyList(),
    val groupId: String? = null,
    val isCompleted: Boolean = false
)

@Serializable
sealed interface GoalProgressDto {
    @Serializable @kotlinx.serialization.SerialName("Numeric") data class Numeric(val current: Double, val target: Double, val unit: String = "") : GoalProgressDto
    @Serializable @kotlinx.serialization.SerialName("Text") data class Text(val value: String) : GoalProgressDto
    @Serializable @kotlinx.serialization.SerialName("Percent") data class Percent(val value: Double) : GoalProgressDto
}

@Serializable
data class MilestoneDto(
    val id: String,
    val title: String,
    val description: String = "",
    val progressThresholdPercent: Double? = null,
    val isCompleted: Boolean = false,
    val order: Int = 0
)

@Serializable data class NoteDto(val id: String, val text: String, val createdAtEpochMillis: Long = System.currentTimeMillis())
@Serializable enum class AttachmentTypeDto { IMAGE, AUDIO, DOCUMENT }
@Serializable data class AttachmentDto(val id: String, val name: String, val uri: String, val type: AttachmentTypeDto, val createdAtEpochMillis: Long = System.currentTimeMillis())
@Serializable data class GoalGroupDto(val id: String, val name: String, val description: String = "", val goalIds: List<String> = emptyList())
@Serializable data class JournalEntryDto(
    val id: String,
    val createdAtEpochMillis: Long = System.currentTimeMillis(),
    val goalUpdates: List<GoalProgressUpdateDto>,
    val comment: String = "",
    val attachments: List<AttachmentDto> = emptyList()
)
@Serializable data class GoalProgressUpdateDto(val goalId: String, val progress: GoalProgressDto, val comment: String = "")
