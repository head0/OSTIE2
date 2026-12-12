package ostie.app

import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import ostie.core.grid.LatLon
import ostie.core.search.Hit
import ostie.core.search.Names
import java.io.Closeable
import java.io.File

/**
 * The names file of the region map (F-21): places, streets and house numbers, searched offline.
 * Format: `docs/formats/names-file.md`.
 */
class NamesIndex private constructor(
    private val db: SQLiteDatabase,
) : Closeable {
    /** Places first (cities, towns, villages…), then streets; nearest first within each kind. */
    fun find(
        text: String,
        near: LatLon,
        limit: Int,
    ): List<Hit> {
        val query = Names.query(text) ?: return emptyList()
        val hits = mutableListOf<Hit>()
        try {
            db.rawQuery(Names.findSql(near, limit), arrayOf(query.match)).use { c ->
                while (c.moveToNext()) {
                    hits +=
                        Names.hit(
                            query,
                            c.getLong(0),
                            c.getInt(1),
                            c.getString(2),
                            c.getString(3),
                            c.getLong(4),
                            c.getLong(5),
                            near,
                            ::house,
                        )
                }
            }
        } catch (e: SQLiteException) {
            // A damaged file finds nothing; coordinates and own points still work.
        }
        return hits
    }

    private fun house(
        street: Long,
        number: String,
    ): LatLon? =
        db.rawQuery(Names.houseSql(street), arrayOf(number)).use { c ->
            if (c.moveToFirst()) LatLon(c.getLong(0) / MICRO, c.getLong(1) / MICRO) else null
        }

    override fun close() = db.close()

    companion object {
        private const val MICRO = 1e6

        /** `null` if the file is not a version 1 names file. */
        fun open(file: File): NamesIndex? =
            try {
                val db =
                    SQLiteDatabase.openDatabase(
                        file.path,
                        null,
                        SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS,
                    )
                val meta = mutableMapOf<String, String>()
                db.rawQuery(Names.META_SQL, null).use { c ->
                    while (c.moveToNext()) meta[c.getString(0)] = c.getString(1)
                }
                if (Names.readable(meta)) {
                    NamesIndex(db)
                } else {
                    db.close()
                    null
                }
            } catch (e: SQLiteException) {
                null
            }
    }
}
