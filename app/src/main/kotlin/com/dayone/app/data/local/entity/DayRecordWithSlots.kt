package com.dayone.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

data class DayRecordWithSlots(
    @Embedded
    val dayRecord: DayRecordEntity,
    @Relation(
        parentColumn = "date",
        entityColumn = "dayDate",
    )
    val slots: List<FeedingSlotEntity>,
)
