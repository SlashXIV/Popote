package com.gabrielifrim.popote.data

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class PlanningRepository(db: PopoteDatabase) {
    private val dao = db.planning()

    fun meals(from: LocalDate, to: LocalDate): Flow<List<PlannedMealEntity>> = dao.meals(from, to)
    suspend fun add(date: LocalDate, recipeId: Long, servings: Int) = dao.insert(listOf(PlannedMealEntity(date = date, recipeId = recipeId, servings = servings)))
    suspend fun setServings(id: Long, servings: Int) = dao.setServings(id, servings)
    suspend fun remove(meal: PlannedMealEntity) = dao.delete(meal.id)
    suspend fun restore(meal: PlannedMealEntity) = dao.insert(listOf(meal))
}
