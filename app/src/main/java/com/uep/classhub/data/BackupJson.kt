package com.uep.classhub.data

import org.json.JSONArray
import org.json.JSONObject

/** Stable, dependency-free JSON format for offline backups and the sync outbox. */
object BackupJson {

    private const val VERSION = 1

    fun encode(snapshot: StudentSnapshot, changes: List<ChangeLogEntity> = emptyList()): String {
        val root = JSONObject()
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("tasks", array(snapshot.tasks) { t ->
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("subject", t.subject)
                    .put("dueDate", t.dueDate)
                    .put("time", t.time)
                    .put("priority", t.priority)
                    .put("isDone", t.isDone)
                    .put("notes", t.notes)
            })
            .put("events", array(snapshot.events) { e ->
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("type", e.type)
                    .put("date", e.date)
                    .put("time", e.time)
                    .put("important", e.important)
                    .put("notes", e.notes)
            })
            .put("attendance", array(snapshot.attendance) { a ->
                JSONObject()
                    .put("id", a.id)
                    .put("date", a.date)
                    .put("subject", a.subject)
                    .put("status", a.status)
            })
            .put("grades", array(snapshot.grades) { g ->
                JSONObject()
                    .put("id", g.id)
                    .put("subject", g.subject)
                    .put("assessment", g.assessment)
                    .put("score", g.score)
                    .put("maxScore", g.maxScore)
                    .put("date", g.date)
            })
            .put("notes", array(snapshot.notes) { n ->
                JSONObject()
                    .put("id", n.id)
                    .put("subject", n.subject)
                    .put("title", n.title)
                    .put("body", n.body)
                    .put("updatedAt", n.updatedAt)
            })
            .put("studySessions", array(snapshot.studySessions) { s ->
                JSONObject()
                    .put("id", s.id)
                    .put("date", s.date)
                    .put("minutes", s.minutes)
            })

        if (changes.isNotEmpty()) {
            root.put(
                "changes",
                array(changes) { c ->
                    JSONObject()
                        .put("entityType", c.entityType)
                        .put("entityId", c.entityId)
                        .put("operation", c.operation)
                        .put("changedAt", c.changedAt)
                }
            )
        }
        return root.toString()
    }

    fun decode(json: String): StudentSnapshot {
        val root = JSONObject(json)
        if (root.optInt("version", -1) != VERSION) {
            throw IllegalArgumentException("Unsupported backup version.")
        }
        return StudentSnapshot(
            tasks = objects(root, "tasks").map { o ->
                TaskEntity(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    subject = o.optString("subject"),
                    dueDate = o.optString("dueDate"),
                    time = o.optString("time"),
                    priority = o.optInt("priority", 1),
                    isDone = o.optBoolean("isDone"),
                    notes = o.optString("notes")
                )
            },
            events = objects(root, "events").map { o ->
                EventEntity(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    type = o.optString("type", "Event"),
                    date = o.optString("date"),
                    time = o.optString("time"),
                    important = o.optBoolean("important"),
                    notes = o.optString("notes")
                )
            },
            attendance = objects(root, "attendance").map { o ->
                AttendanceEntity(
                    id = o.optLong("id"),
                    date = o.optString("date"),
                    subject = o.optString("subject"),
                    status = o.optString("status", "Present")
                )
            },
            grades = objects(root, "grades").map { o ->
                GradeEntity(
                    id = o.optLong("id"),
                    subject = o.optString("subject"),
                    assessment = o.optString("assessment"),
                    score = o.optDouble("score", 0.0),
                    maxScore = o.optDouble("maxScore", 100.0),
                    date = o.optString("date")
                )
            },
            notes = objects(root, "notes").map { o ->
                NoteEntity(
                    id = o.optLong("id"),
                    subject = o.optString("subject"),
                    title = o.optString("title"),
                    body = o.optString("body"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            },
            studySessions = objects(root, "studySessions").map { o ->
                StudySessionEntity(
                    id = o.optLong("id"),
                    date = o.optString("date"),
                    minutes = o.optInt("minutes")
                )
            }
        )
    }

    private fun <T> array(items: List<T>, encode: (T) -> JSONObject): JSONArray =
        JSONArray().apply { items.forEach { put(encode(it)) } }

    private fun objects(root: JSONObject, key: String): List<JSONObject> {
        val values = root.optJSONArray(key) ?: return emptyList()
        return (0 until values.length()).map { values.getJSONObject(it) }
    }
}
