package com.sublite.app.data

import android.content.Context
import com.sublite.app.model.ProjectInfo
import com.sublite.app.model.SubtitleCue
import com.sublite.app.model.SubtitleDocumentMetadata
import com.sublite.app.model.SubtitleFormat
import com.sublite.app.parser.SubtitleParser
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ProjectRepository(context: Context) {

    private val rootDir = File(context.filesDir, "sublite_projects").apply { mkdirs() }
    private val indexFile = File(rootDir, "projects_index.json")
    private val prefsFile = File(rootDir, "app_prefs.json")

    private fun projectDir(projectId: String): File =
        File(rootDir, projectId).apply { mkdirs() }

    private fun workingFile(projectId: String): File =
        File(projectDir(projectId), "working_copy.sub")

    private fun prevBackupFile(projectId: String): File =
        File(projectDir(projectId), "backup_prev.sub")

    private fun originalFile(projectId: String): File =
        File(projectDir(projectId), "original_backup.sub")

    fun loadProjectsIndex(): List<ProjectInfo> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            val list = ArrayList<ProjectInfo>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ProjectInfo(
                        id = obj.getString("id"),
                        name = obj.optString("name", "Proje"),
                        sourceFileName = obj.optString("sourceFileName", "altyazi.srt"),
                        format = runCatching {
                            SubtitleFormat.valueOf(obj.optString("format", "SRT"))
                        }.getOrDefault(SubtitleFormat.SRT),
                        cueCount = obj.optInt("cueCount", 0),
                        videoUri = obj.optString("videoUri", ""),
                        lastPositionMs = obj.optLong("lastPositionMs", 0L),
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        lastSavedAt = obj.optLong("lastSavedAt", 0L),
                        hasUnexportedChanges = obj.optBoolean("hasUnexportedChanges", false)
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveProjectsIndex(projects: List<ProjectInfo>) {
        val arr = JSONArray()
        for (p in projects) {
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("sourceFileName", p.sourceFileName)
                    put("format", p.format.name)
                    put("cueCount", p.cueCount)
                    put("videoUri", p.videoUri)
                    put("lastPositionMs", p.lastPositionMs)
                    put("createdAt", p.createdAt)
                    put("updatedAt", p.updatedAt)
                    put("lastSavedAt", p.lastSavedAt)
                    put("hasUnexportedChanges", p.hasUnexportedChanges)
                }
            )
        }
        atomicWriteText(indexFile, arr.toString())
    }

    fun getLastActiveProjectId(): String? {
        if (!prefsFile.exists()) return null
        return try {
            JSONObject(prefsFile.readText(Charsets.UTF_8)).optString("lastProjectId").ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    fun setLastActiveProjectId(projectId: String?) {
        val obj = JSONObject().apply {
            put("lastProjectId", projectId.orEmpty())
        }
        atomicWriteText(prefsFile, obj.toString())
    }

    fun createNewProject(name: String, format: SubtitleFormat): ProjectInfo {
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val ext = when (format) {
            SubtitleFormat.SRT -> "srt"
            SubtitleFormat.ASS -> "ass"
            SubtitleFormat.SSA -> "ssa"
        }
        val info = ProjectInfo(
            id = id,
            name = name.ifBlank { "Yeni Proje" },
            sourceFileName = "${name.ifBlank { "yeni" }}.$ext",
            format = format,
            cueCount = 0,
            createdAt = now,
            updatedAt = now,
            lastSavedAt = now
        )
        saveWorkingCopy(info, SubtitleDocumentMetadata(fileName = info.sourceFileName, format = format), emptyList())
        val updatedList = loadProjectsIndex().toMutableList().apply { add(0, info) }
        saveProjectsIndex(updatedList)
        setLastActiveProjectId(id)
        return info
    }

    fun saveOriginalCopy(projectId: String, rawBytes: ByteArray) {
        val orig = originalFile(projectId)
        val tmp = File(orig.parentFile, "${orig.name}.tmp")
        tmp.writeBytes(rawBytes)
        if (orig.exists()) orig.delete()
        if (!tmp.renameTo(orig)) {
            tmp.copyTo(orig, overwrite = true)
            tmp.delete()
        }
    }

    fun saveWorkingCopy(
        project: ProjectInfo,
        metadata: SubtitleDocumentMetadata,
        cues: List<SubtitleCue>
    ) {
        val target = workingFile(project.id)
        val prev = prevBackupFile(project.id)
        val tmp = File(target.parentFile, "${target.name}.tmp")

        tmp.outputStream().use { out ->
            when (metadata.format) {
                SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, cues)
                SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, cues, metadata)
            }
        }

        // Keep previous generation backup before rotating
        if (target.exists() && target.length() > 0L) {
            target.copyTo(prev, overwrite = true)
            target.delete()
        }
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    fun loadWorkingCopy(project: ProjectInfo): Pair<SubtitleDocumentMetadata, List<SubtitleCue>> {
        val target = workingFile(project.id)
        val fallback = prevBackupFile(project.id)
        val fileToRead = when {
            target.exists() && target.length() > 0L -> target
            fallback.exists() && fallback.length() > 0L -> fallback
            else -> return SubtitleDocumentMetadata(
                fileName = project.sourceFileName,
                format = project.format
            ) to emptyList()
        }
        return fileToRead.inputStream().use { stream ->
            SubtitleParser.parse(stream, project.sourceFileName)
        }
    }

    fun deleteProject(projectId: String) {
        projectDir(projectId).deleteRecursively()
        val updated = loadProjectsIndex().filterNot { it.id == projectId }
        saveProjectsIndex(updated)
        if (getLastActiveProjectId() == projectId) {
            setLastActiveProjectId(updated.firstOrNull()?.id)
        }
    }

    fun exportProjectBackupJson(
        project: ProjectInfo,
        metadata: SubtitleDocumentMetadata,
        cues: List<SubtitleCue>
    ): String {
        val subText = java.io.ByteArrayOutputStream().use { out ->
            when (metadata.format) {
                SubtitleFormat.SRT -> SubtitleParser.writeSrt(out, cues)
                SubtitleFormat.ASS, SubtitleFormat.SSA -> SubtitleParser.writeAss(out, cues, metadata)
            }
            out.toString(Charsets.UTF_8.name())
        }
        return JSONObject().apply {
            put("app", "SubLite")
            put("version", 2)
            put("name", project.name)
            put("sourceFileName", project.sourceFileName)
            put("format", project.format.name)
            put("videoUri", project.videoUri)
            put("lastPositionMs", project.lastPositionMs)
            put("content", subText)
        }.toString(2)
    }

    fun importProjectBackupJson(rawJson: String): Triple<ProjectInfo, SubtitleDocumentMetadata, List<SubtitleCue>> {
        val obj = JSONObject(rawJson)
        val name = obj.optString("name", "Yedek Proje")
        val sourceFileName = obj.optString("sourceFileName", "yedek.ass")
        val format = runCatching {
            SubtitleFormat.valueOf(obj.optString("format", "ASS"))
        }.getOrDefault(SubtitleFormat.ASS)
        val content = obj.getString("content")
        val (meta, cues) = SubtitleParser.parse(content.byteInputStream(Charsets.UTF_8), sourceFileName)
        val now = System.currentTimeMillis()
        val info = ProjectInfo(
            id = UUID.randomUUID().toString(),
            name = name,
            sourceFileName = sourceFileName,
            format = format,
            cueCount = cues.size,
            videoUri = obj.optString("videoUri", ""),
            lastPositionMs = obj.optLong("lastPositionMs", 0L),
            createdAt = now,
            updatedAt = now,
            lastSavedAt = now,
            hasUnexportedChanges = true
        )
        saveWorkingCopy(info, meta, cues)
        val list = loadProjectsIndex().toMutableList().apply { add(0, info) }
        saveProjectsIndex(list)
        setLastActiveProjectId(info.id)
        return Triple(info, meta, cues)
    }

    private fun atomicWriteText(target: File, content: String) {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}
