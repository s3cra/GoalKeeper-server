package com.samsung.goalkeeper

import com.samsung.goalkeeper.data.Database
import com.samsung.goalkeeper.domain.GoalDto
import com.samsung.goalkeeper.domain.JournalEntryDto
import com.samsung.goalkeeper.domain.GoalGroupDto
import com.samsung.goalkeeper.domain.MilestoneDto
import com.samsung.goalkeeper.domain.NoteDto
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json

fun Application.module() {
    val database = Database()
    install(CallLogging)
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            call.application.environment.log.error("Request failed", cause)
            call.respond(HttpStatusCode.InternalServerError, mapOf("error" to "Внутренняя ошибка сервера"))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Некорректный запрос"))
        }
        exception<ContentTransformationException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Проверьте формат JSON"))
        }
    }

    routing {
        get("/health") { call.respond(mapOf("status" to "ok")) }

        route("/api/v1") {
            route("/goals") {
                get {
                    call.respond(database.getGoals(call.ownerId()))
                }
                post {
                    val goal = call.receive<GoalDto>()
                    require(goal.title.isNotBlank()) { "Название обязательно" }
                    call.respond(HttpStatusCode.Created, database.saveGoal(call.ownerId(), goal))
                }
                put("/{id}") {
                    val id = call.parameters["id"] ?: error("Missing id")
                    val goal = call.receive<GoalDto>().copy(id = id)
                    call.respond(database.saveGoal(call.ownerId(), goal))
                }
                delete("/{id}") {
                    val id = call.parameters["id"] ?: error("Missing id")
                    database.deleteGoal(call.ownerId(), id)
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/{goalId}/milestones") {
                    val goalId = call.parameters["goalId"] ?: error("Missing goal id")
                    val milestone = call.receive<MilestoneDto>()
                    call.respond(HttpStatusCode.Created, database.updateMilestone(call.ownerId(), goalId, milestone))
                }
                put("/{goalId}/milestones/{milestoneId}") {
                    val goalId = call.parameters["goalId"] ?: error("Missing goal id")
                    val milestoneId = call.parameters["milestoneId"] ?: error("Missing milestone id")
                    val milestone = call.receive<MilestoneDto>().copy(id = milestoneId)
                    call.respond(database.updateMilestone(call.ownerId(), goalId, milestone))
                }
                delete("/{goalId}/milestones/{milestoneId}") {
                    database.deleteMilestone(call.ownerId(), call.parameters["goalId"]!!, call.parameters["milestoneId"]!!)
                    call.respond(HttpStatusCode.NoContent)
                }
                post("/{goalId}/notes") {
                    val goalId = call.parameters["goalId"] ?: error("Missing goal id")
                    call.respond(HttpStatusCode.Created, database.addNote(call.ownerId(), goalId, call.receive<NoteDto>()))
                }
                delete("/{goalId}/notes/{noteId}") {
                    database.deleteNote(call.ownerId(), call.parameters["goalId"]!!, call.parameters["noteId"]!!)
                    call.respond(HttpStatusCode.NoContent)
                }
                put("/{goalId}/group") {
                    val goalId = call.parameters["goalId"] ?: error("Missing goal id")
                    val request = call.receive<Map<String, String?>>()
                    database.setGoalGroup(call.ownerId(), goalId, request["groupId"])
                    call.respond(HttpStatusCode.NoContent)
                }
            }

            route("/goal-groups") {
                get { call.respond(database.getGroups(call.ownerId())) }
                post {
                    val group = call.receive<GoalGroupDto>()
                    call.respond(HttpStatusCode.Created, database.saveGroup(call.ownerId(), group))
                }
                put("/{id}") {
                    val id = call.parameters["id"] ?: error("Missing id")
                    call.respond(database.saveGroup(call.ownerId(), call.receive<GoalGroupDto>().copy(id = id)))
                }
                delete("/{id}") {
                    database.deleteGroup(call.ownerId(), call.parameters["id"] ?: error("Missing id"))
                    call.respond(HttpStatusCode.NoContent)
                }
            }

            route("/progress-journal") {
                get { call.respond(database.getJournal(call.ownerId())) }
                post {
                    val entry = call.receive<JournalEntryDto>()
                    call.respond(HttpStatusCode.Created, database.saveJournal(call.ownerId(), entry))
                }
                delete("/{id}") {
                    database.deleteJournal(call.ownerId(), call.parameters["id"] ?: error("Missing id"))
                    call.respond(HttpStatusCode.NoContent)
                }
            }
        }
    }
}

private fun io.ktor.server.application.ApplicationCall.ownerId(): String =
    request.headers["X-User-Id"]?.takeIf(String::isNotBlank) ?: "local-demo"
