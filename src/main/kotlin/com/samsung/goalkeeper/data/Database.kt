package com.samsung.goalkeeper.data

import com.samsung.goalkeeper.domain.*
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.flywaydb.core.Flyway
import java.sql.Connection
import java.util.UUID

class Database {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    private val source = HikariDataSource(HikariConfig().apply {
        jdbcUrl = System.getenv("DATABASE_URL") ?: "jdbc:postgresql://localhost:5432/goalkeeper"
        username = System.getenv("DATABASE_USER") ?: "goalkeeper"
        password = System.getenv("DATABASE_PASSWORD") ?: "goalkeeper_local"
        maximumPoolSize = 8
    })

    init {
        Flyway.configure().dataSource(source).locations("classpath:db/migration").load().migrate()
    }

    fun getGoals(owner: String) = source.connection.use { c ->
        c.prepareStatement("SELECT payload::text FROM goals WHERE owner_id=? ORDER BY updated_at DESC").use { ps ->
            ps.setString(1, owner)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(json.decodeFromString<GoalDto>(rs.getString(1))) } }
        }
    }

    fun saveGoal(owner: String, goal: GoalDto): GoalDto {
        val normalized = goal.copy(id = goal.id.ifBlank { UUID.randomUUID().toString() })
        source.connection.use { c ->
            c.prepareStatement("""
                INSERT INTO goals(id, owner_id, payload) VALUES (?::uuid, ?, ?::jsonb)
                ON CONFLICT(id) DO UPDATE SET payload=EXCLUDED.payload, updated_at=now()
                WHERE goals.owner_id=EXCLUDED.owner_id
            """.trimIndent()).use { ps ->
                ps.setString(1, normalized.id); ps.setString(2, owner); ps.setString(3, json.encodeToString(normalized)); ps.executeUpdate()
            }
        }
        return normalized
    }

    fun deleteGoal(owner: String, id: String) = source.connection.use { c ->
        c.prepareStatement("DELETE FROM goals WHERE id=?::uuid AND owner_id=?").use { it.setString(1,id); it.setString(2,owner); it.executeUpdate() }
    }

    fun updateMilestone(owner: String, goalId: String, milestone: MilestoneDto): MilestoneDto {
        val goal = getGoal(owner, goalId)
        val current = goal.milestones.filterNot { it.id == milestone.id }
        saveGoal(owner, goal.copy(milestones = (current + milestone).sortedBy { it.order }))
        return milestone
    }

    fun deleteMilestone(owner: String, goalId: String, milestoneId: String) {
        val goal = getGoal(owner, goalId)
        saveGoal(owner, goal.copy(milestones = goal.milestones.filterNot { it.id == milestoneId }))
    }

    fun addNote(owner: String, goalId: String, note: NoteDto): NoteDto {
        val goal = getGoal(owner, goalId)
        saveGoal(owner, goal.copy(notes = goal.notes + note))
        return note
    }

    fun deleteNote(owner: String, goalId: String, noteId: String) {
        val goal = getGoal(owner, goalId)
        saveGoal(owner, goal.copy(notes = goal.notes.filterNot { it.id == noteId }))
    }

    fun setGoalGroup(owner: String, goalId: String, groupId: String?) {
        val goal = getGoal(owner, goalId)
        saveGoal(owner, goal.copy(groupId = groupId))
    }

    fun getGroups(owner: String) = source.connection.use { c ->
        c.prepareStatement("""SELECT payload::text FROM goal_groups WHERE owner_id=? ORDER BY payload->>'name'""").use { ps ->
            ps.setString(1, owner)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(json.decodeFromString<GoalGroupDto>(rs.getString(1))) } }
        }
    }

    fun saveGroup(owner: String, group: GoalGroupDto): GoalGroupDto {
        val value = group.copy(id = group.id.ifBlank { UUID.randomUUID().toString() })
        source.connection.use { c ->
            c.prepareStatement("""
              INSERT INTO goal_groups(id,owner_id,payload) VALUES (?::uuid,?,?::jsonb)
              ON CONFLICT(id) DO UPDATE SET payload=EXCLUDED.payload WHERE goal_groups.owner_id=EXCLUDED.owner_id
            """.trimIndent()).use { it.setString(1,value.id); it.setString(2,owner); it.setString(3,json.encodeToString(value)); it.executeUpdate() }
        }
        return value
    }

    fun deleteGroup(owner: String, id: String) = source.connection.use { c ->
        c.autoCommit = false
        try {
            c.prepareStatement("DELETE FROM goal_groups WHERE id=?::uuid AND owner_id=?").use { it.setString(1,id); it.setString(2,owner); it.executeUpdate() }
            c.prepareStatement("UPDATE goals SET payload=jsonb_set(payload,'{groupId}','null'::jsonb),updated_at=now() WHERE owner_id=? AND payload->>'groupId'=?").use { it.setString(1,owner); it.setString(2,id); it.executeUpdate() }
            c.commit()
        } catch (e: Exception) { c.rollback(); throw e }
    }

    fun getJournal(owner: String) = source.connection.use { c ->
        c.prepareStatement("SELECT payload::text FROM progress_journal WHERE owner_id=? ORDER BY created_at DESC").use { ps ->
            ps.setString(1,owner)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(json.decodeFromString<JournalEntryDto>(rs.getString(1))) } }
        }
    }

    fun deleteJournal(owner: String, id: String) = source.connection.use { c ->
        c.prepareStatement("DELETE FROM progress_journal WHERE id=?::uuid AND owner_id=?").use {
            it.setString(1, id)
            it.setString(2, owner)
            it.executeUpdate()
        }
    }

    fun saveJournal(owner: String, entry: JournalEntryDto): JournalEntryDto {
        val value = entry.copy(id = entry.id.ifBlank { UUID.randomUUID().toString() })
        source.connection.use { c ->
            c.prepareStatement("INSERT INTO progress_journal(id,owner_id,payload) VALUES (?::uuid,?,?::jsonb) ON CONFLICT(id) DO NOTHING").use {
                it.setString(1,value.id); it.setString(2,owner); it.setString(3,json.encodeToString(value)); it.executeUpdate()
            }
        }
        return value
    }

    private fun getGoal(owner: String, id: String): GoalDto = source.connection.use { c ->
        c.prepareStatement("SELECT payload::text FROM goals WHERE id=?::uuid AND owner_id=?").use { ps ->
            ps.setString(1,id); ps.setString(2,owner)
            ps.executeQuery().use { rs -> if (rs.next()) json.decodeFromString(rs.getString(1)) else throw NoSuchElementException("Цель не найдена") }
        }
    }
}
