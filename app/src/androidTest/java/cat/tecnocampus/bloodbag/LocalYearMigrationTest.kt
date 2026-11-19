package cat.tecnocampus.bloodbag

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cat.tecnocampus.bloodbag.data.DemoRepository
import cat.tecnocampus.bloodbag.data.LocalStore
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LocalYearMigrationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun withStoredValue(store: String, key: String, json: String, action: () -> Unit) {
        val prefs = context.getSharedPreferences(store, 0)
        val previous = prefs.getString(key, null)
        try {
            check(prefs.edit().putString(key, json).commit())
            action()
        } finally {
            check(prefs.edit().apply { if (previous == null) remove(key) else putString(key, previous) }.commit())
        }
    }

    @Test fun legacyDemoGroupsLoadAsOneYearWithoutResettingHistoryOrReservations() {
        val legacy = """{
          "students":[
            {"uid":"legacy-a","profile":{"name":"A","email":"a@edu.tecnocampus.cat","degree":"inf","year":2,"group":"A"}},
            {"uid":"legacy-b","profile":{"name":"B","email":"b@edu.tecnocampus.cat","degree":"inf","year":2,"group":"B"}}
          ],
          "campaigns":[],
          "reservations":[{"uid":"legacy-a","campaign":"past","slot":"10:00","status":"attended"}],
          "receipts":[{"uid":"legacy-a","campaign":"past","points":165,"at":1000},{"uid":"legacy-b","campaign":"past","points":150,"at":1000}],
          "codes":[],"census":{"inf":480}
        }"""
        withStoredValue("bloodbag_demo_v2", "world", legacy) {
            val repository = DemoRepository(context)
            val snapshot = repository.snapshot("legacy-a", admin = true)
            assertEquals(2, snapshot.students.size)
            assertEquals(setOf("inf-2"), snapshot.members.map { it.yearKey }.toSet())
            assertEquals(315, snapshot.members.sumOf { it.points })
            assertEquals(165, snapshot.donations.single().points)
            assertEquals("attended", snapshot.reservations.single().status)
            repository.setCensus("inf", 500) // A normal save drops only obsolete profile fields.
            val stored = JSONObject(context.getSharedPreferences("bloodbag_demo_v2", 0).getString("world", "{}")!!)
            assertFalse(stored.getJSONArray("students").getJSONObject(0).getJSONObject("profile").has("group"))
            assertEquals(315, DemoRepository(context).snapshot("legacy-a").members.sumOf { it.points })
        }
    }

    @Test fun legacyPrototypeProfileRetainsPointsWhileDroppingItsGroup() {
        val legacy = """{
          "profile":{"name":"Legacy","email":"legacy@edu.tecnocampus.cat","degree":"info","year":4,"group":"B"},
          "movements":[{"title":"Donació","points":150,"date":"2026-11-01"}],
          "donations":[{"campaign":"past","date":"2026-11-01"}],"codes":["USED"]
        }"""
        withStoredValue("bloodbag_demo_v1", "state", legacy) {
            val store = LocalStore(context)
            val loaded = store.load()
            assertEquals("info-4", loaded.profile!!.yearKey)
            assertEquals(150, loaded.points)
            assertEquals(1, loaded.donations.size)
            assertEquals(setOf("USED"), loaded.usedCodes)
            store.save(loaded)
            val saved = JSONObject(context.getSharedPreferences("bloodbag_demo_v1", 0).getString("state", "{}")!!)
            assertFalse(saved.getJSONObject("profile").has("group"))
            assertEquals(loaded, store.load())
        }
    }
}
