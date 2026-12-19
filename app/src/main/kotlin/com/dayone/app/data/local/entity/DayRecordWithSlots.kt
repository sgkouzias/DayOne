package com.dayone.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/**
 * Room relation joining a [DayRecordEntity] with all child [FeedingSlotEntity] rows for that date.
 */
data class DayRecordWithSlots(
    @Embedded
    val dayRecord: DayRecordEntity,
    @Relation(
        parentColumn = "date",
        entityColumn = "dayDate",
    )
    val slots: List<FeedingSlotEntity>,
)
