package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.example.data.local.entity.SubTaskEntity
import com.example.data.local.entity.TaskBreakdownEntity
import kotlinx.coroutines.flow.Flow

data class TaskWithSubTasks(
    @Embedded val task: TaskBreakdownEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "taskId"
    )
    val subTasks: List<SubTaskEntity>
)

@Dao
interface TaskBreakdownDao {
    @Transaction
    @Query("SELECT * FROM task_breakdowns WHERE ownerUid = :uid ORDER BY createdAt DESC")
    fun observeTasksWithSubTasks(uid: String): Flow<List<TaskWithSubTasks>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskBreakdownEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubTasks(subTasks: List<SubTaskEntity>)

    @Query("UPDATE sub_tasks SET done = :done WHERE id = :subTaskId")
    suspend fun updateSubTaskDone(subTaskId: Long, done: Boolean)

    @Query("UPDATE task_breakdowns SET completed = :completed WHERE id = :taskId AND ownerUid = :uid")
    suspend fun updateTaskCompleted(taskId: Long, uid: String, completed: Boolean)

    @Query("DELETE FROM task_breakdowns WHERE id = :taskId AND ownerUid = :uid")
    suspend fun deleteTask(taskId: Long, uid: String)
}
