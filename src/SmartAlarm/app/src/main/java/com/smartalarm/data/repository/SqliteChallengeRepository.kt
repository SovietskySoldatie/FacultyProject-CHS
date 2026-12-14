package com.smartalarm.data.repository

import com.smartalarm.data.local.AlarmDatabaseHelper
import com.smartalarm.domain.model.Challenge
import com.smartalarm.domain.repository.ChallengeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SqliteChallengeRepository(
    private val dbHelper: AlarmDatabaseHelper
) : ChallengeRepository {

    private val challengesFlow = MutableStateFlow(dbHelper.getAllChallenges())

    override fun getAllChallenges(): Flow<List<Challenge>> = challengesFlow.asStateFlow()

    override suspend fun toggleChallengeActive(id: String, isActive: Boolean) = withContext(Dispatchers.IO) {
        dbHelper.updateChallengeActive(id, isActive)
        challengesFlow.value = dbHelper.getAllChallenges()
    }

    override suspend fun getRandomActiveChallenge(): Challenge? = withContext(Dispatchers.IO) {
        val current = dbHelper.getAllChallenges()
        challengesFlow.value = current
        current.filter { it.isActiveInPool }.randomOrNull()
    }
}
