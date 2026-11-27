package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.ExtraExpenseData
import com.example.domain.FuelSettingHistoryItem
import com.example.domain.WorkEntryData

@Entity(
    tableName = "work_entries",
    indices = [Index(value = ["endAt"]), Index(value = ["startAt"])]
)
data class WorkEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val endAt: Long,
    val durationMin: Int,
    val startAt: Long,
    val incomeKopecks: Long,
    val tipsKopecks: Long,
    val mileageKm: Double,
    val orders: Int?,
    val fuelPriceSnapshot: Double,
    val fuelConsumptionSnapshot: Double,
    val fuelCostKopecks: Long,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "extra_expenses",
    foreignKeys = [
        ForeignKey(
            entity = WorkEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["entryId"]), Index(value = ["title"])]
)
data class ExtraExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val entryId: Long,
    val title: String,
    val amountKopecks: Long
)

@Entity(
    tableName = "fuel_history",
    indices = [Index(value = ["changedAt"])]
)
data class FuelHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val changedAt: Long,
    val fuelPrice: Double,
    val fuelConsumption: Double
)

data class WorkEntryWithExpenses(
    @Embedded val entry: WorkEntryEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val expenses: List<ExtraExpenseEntity>
) {
    fun toDomain(): WorkEntryData = WorkEntryData(
        id = entry.id,
        endAt = entry.endAt,
        durationMin = entry.durationMin,
        startAt = entry.startAt,
        incomeKopecks = entry.incomeKopecks,
        tipsKopecks = entry.tipsKopecks,
        mileageKm = entry.mileageKm,
        orders = entry.orders,
        fuelPriceSnapshot = entry.fuelPriceSnapshot,
        fuelConsumptionSnapshot = entry.fuelConsumptionSnapshot,
        fuelCostKopecks = entry.fuelCostKopecks,
        note = entry.note,
        createdAt = entry.createdAt,
        updatedAt = entry.updatedAt,
        extraExpenses = expenses.map { it.toDomain() }
    )
}

fun ExtraExpenseEntity.toDomain(): ExtraExpenseData = ExtraExpenseData(
    id = id,
    entryId = entryId,
    title = title,
    amountKopecks = amountKopecks
)

fun FuelHistoryEntity.toDomain(): FuelSettingHistoryItem = FuelSettingHistoryItem(
    id = id,
    changedAt = changedAt,
    fuelPrice = fuelPrice,
    fuelConsumption = fuelConsumption
)

fun WorkEntryData.toEntity(): WorkEntryEntity = WorkEntryEntity(
    id = id,
    endAt = endAt,
    durationMin = durationMin,
    startAt = startAt,
    incomeKopecks = incomeKopecks,
    tipsKopecks = tipsKopecks,
    mileageKm = mileageKm,
    orders = orders,
    fuelPriceSnapshot = fuelPriceSnapshot,
    fuelConsumptionSnapshot = fuelConsumptionSnapshot,
    fuelCostKopecks = fuelCostKopecks,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)
