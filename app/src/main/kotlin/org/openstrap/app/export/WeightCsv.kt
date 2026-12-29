package org.openstrap.app.export

import org.openstrap.app.data.db.WeighIn
import java.time.Instant

internal fun WeighIn.redacted() = if (deleted) copy(kg = 0f, origin = null) else this

internal fun restoredWeighIn(row: CsvRow): WeighIn {
    val value = WeighIn(
        row.string("id"), row.long("epoch"), row.float("kg"), row.intOrNull("source") ?: WeighIn.TYPED,
        if (row.has("origin")) row.string("origin") else null, row.longOrNull("updated_ms") ?: 0, row.bool("deleted"),
    )
    require(value.id.isNotBlank() && value.time in 0..Instant.now().epochSecond)
    require(value.deleted || value.kg in org.openstrap.app.data.Weights.RANGE_KG)
    return value.redacted()
}
