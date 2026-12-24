package com.example.data.repository

import com.example.data.local.dao.FocusSessionDao
import com.example.data.local.dao.TaskBreakdownDao
import com.example.data.local.dao.TaskWithSubTasks
import com.example.data.local.entity.FocusSessionEntity
import com.example.data.local.entity.SubTaskEntity
import com.example.data.local.entity.TaskBreakdownEntity
import kotlinx.coroutines.flow.Flow

class FocusTaskRepository(
    private val focusSessionDao: FocusSessionDao,
    private val taskBreakdownDao: TaskBreakdownDao
) {
    fun observeFocusSessions(uid: String): Flow<List<FocusSessionEntity>> =
        focusSessionDao.observeSessions(uid)

    fun observeTasksWithSubTasks(uid: String): Flow<List<TaskWithSubTasks>> =
        taskBreakdownDao.observeTasksWithSubTasks(uid)

    suspend fun saveCompletedFocusSession(
        uid: String,
        label: String,
        mode: String,
        durationMinutes: Int
    ) {
        focusSessionDao.insertSession(
            FocusSessionEntity(
                ownerUid = uid,
                label = label.trim().ifBlank { "Sesi Fokus Tenang" },
                mode = mode,
                durationMinutes = durationMinutes.coerceAtLeast(1)
            )
        )
    }

    suspend fun deleteFocusSession(id: Long, uid: String) {
        focusSessionDao.deleteSession(id, uid)
    }

    suspend fun createTaskBreakdown(
        uid: String,
        title: String,
        category: String,
        dueDateLabel: String,
        subTaskTitles: List<Pair<String, Int>>
    ) {
        val taskId = taskBreakdownDao.insertTask(
            TaskBreakdownEntity(
                ownerUid = uid,
                title = title.trim(),
                category = category.trim().ifBlank { "Akademik" },
                dueDateLabel = dueDateLabel.trim().ifBlank { "Minggu Ini" }
            )
        )
        val steps = subTaskTitles
            .filter { it.first.isNotBlank() }
            .map { (stepTitle, mins) ->
                SubTaskEntity(
                    taskId = taskId,
                    title = stepTitle.trim(),
                    estimatedMinutes = mins.coerceIn(5, 120)
                )
            }
        if (steps.isNotEmpty()) {
            taskBreakdownDao.insertSubTasks(steps)
        }
    }

    suspend fun toggleSubTask(
        uid: String,
        taskWithSubTasks: TaskWithSubTasks,
        subTaskId: Long,
        newDone: Boolean
    ) {
        taskBreakdownDao.updateSubTaskDone(subTaskId, newDone)
        val allDone = taskWithSubTasks.subTasks.all { sub ->
            if (sub.id == subTaskId) newDone else sub.done
        }
        taskBreakdownDao.updateTaskCompleted(taskWithSubTasks.task.id, uid, allDone)
    }

    suspend fun deleteTask(taskId: Long, uid: String) {
        taskBreakdownDao.deleteTask(taskId, uid)
    }
}
