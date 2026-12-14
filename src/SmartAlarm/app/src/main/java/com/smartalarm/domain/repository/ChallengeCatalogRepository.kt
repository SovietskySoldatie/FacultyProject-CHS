package com.smartalarm.domain.repository

import com.smartalarm.domain.model.ChallengeCatalogItem
import com.smartalarm.domain.model.ChallengeType

interface ChallengeCatalogRepository {
    fun getAllItems(): List<ChallengeCatalogItem>
    fun getItemsByType(type: ChallengeType): List<ChallengeCatalogItem>
    fun getItemById(id: String): ChallengeCatalogItem?
}
