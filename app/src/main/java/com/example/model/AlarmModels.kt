package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class SoundCategory(val displayName: String) {
    WEATHER("Weather"),
    ANIMALS("Animals")
}

enum class AnimalHabitat(val label: String) {
    FARM("Farm & Pasture"),
    BIRDS("Birds"),
    WILD_JUNGLE("Wild & Jungle"),
    WATER_BUGS("Water & Bugs")
}

enum class NaturalSound(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: SoundCategory,
    val acousticNote: String,
    val habitat: AnimalHabitat? = null
) {
    // --- Weather Soundscapes ---
    GENTLE_RAIN(
        id = "gentle_rain",
        title = "Gentle Morning Rain",
        subtitle = "Soft rainfall with crystal dew drops",
        category = SoundCategory.WEATHER,
        acousticNote = "Warm pink-filtered rain wash"
    ),
    DISTANT_THUNDER(
        id = "distant_thunder",
        title = "Rolling Distant Thunder",
        subtitle = "Mellow storm swells over steady rain",
        category = SoundCategory.WEATHER,
        acousticNote = "Low-frequency rolling resonance"
    ),
    OCEAN_SURF(
        id = "ocean_surf",
        title = "Dawn Ocean Surf",
        subtitle = "Rhythmic tidal waves on coastal shore",
        category = SoundCategory.WEATHER,
        acousticNote = "Slow breathing surf modulation"
    ),
    ALPINE_WIND(
        id = "alpine_wind",
        title = "Alpine Wind & Pines",
        subtitle = "Breezes sweeping through cedar ridges",
        category = SoundCategory.WEATHER,
        acousticNote = "Dual harmonic wind sweeps"
    ),

    // --- Farm & Pasture Animals ---
    PASTURE_COWS(
        id = "pasture_cows",
        title = "Pasture Cows",
        subtitle = "Warm meadow moos in golden morning grass",
        category = SoundCategory.ANIMALS,
        acousticNote = "Deep resonant grazing calls & breeze",
        habitat = AnimalHabitat.FARM
    ),
    MEADOW_SHEEP(
        id = "meadow_sheep",
        title = "Meadow Sheep",
        subtitle = "Gentle lambs and flock bleating across hills",
        category = SoundCategory.ANIMALS,
        acousticNote = "Soft rhythmic pasture bleats",
        habitat = AnimalHabitat.FARM
    ),
    MORNING_ROOSTER(
        id = "morning_rooster",
        title = "Morning Rooster",
        subtitle = "Classic sunrise crow from the farmyard",
        category = SoundCategory.ANIMALS,
        acousticNote = "Bright 4-note dawn crowing",
        habitat = AnimalHabitat.FARM
    ),
    BARNYARD_GOATS(
        id = "barnyard_goats",
        title = "Hillside Goats",
        subtitle = "Playful goats calling in crisp hillside air",
        category = SoundCategory.ANIMALS,
        acousticNote = "Lively vibrato hillside bleats",
        habitat = AnimalHabitat.FARM
    ),
    FARM_DUCKS(
        id = "farm_ducks",
        title = "Pond Ducks",
        subtitle = "Cheerful mallards quacking on morning ripples",
        category = SoundCategory.ANIMALS,
        acousticNote = "Warm nasal quacks & gentle water",
        habitat = AnimalHabitat.FARM
    ),
    COUNTRY_HORSE(
        id = "country_horse",
        title = "Country Horses",
        subtitle = "Soft morning whinny across open paddocks",
        category = SoundCategory.ANIMALS,
        acousticNote = "Descending melodic whinny & meadow air",
        habitat = AnimalHabitat.FARM
    ),
    FARM_PIGS(
        id = "farm_pigs",
        title = "Orchard Pigs",
        subtitle = "Warm friendly oinks in sunlit hay",
        category = SoundCategory.ANIMALS,
        acousticNote = "Rhythmic low snort-oink pulses",
        habitat = AnimalHabitat.FARM
    ),
    CLUCKING_CHICKENS(
        id = "clucking_chickens",
        title = "Sunrise Hens",
        subtitle = "Soft clucking chickens & cozy coop rustle",
        category = SoundCategory.ANIMALS,
        acousticNote = "Gentle staccato hen clucking",
        habitat = AnimalHabitat.FARM
    ),
    FRIENDLY_DOG(
        id = "friendly_dog",
        title = "Farmhouse Dogs",
        subtitle = "Friendly distant woofs greeting sunrise",
        category = SoundCategory.ANIMALS,
        acousticNote = "Warm muffled morning barks",
        habitat = AnimalHabitat.FARM
    ),
    PURRING_CAT(
        id = "purring_cat",
        title = "Sunbeam Cat",
        subtitle = "Cozy rhythmic purring & soft morning meow",
        category = SoundCategory.ANIMALS,
        acousticNote = "26 Hz soothing purr & gentle meow",
        habitat = AnimalHabitat.FARM
    ),

    // --- Birds & Dawn Chorus ---
    DAWN_SONGBIRDS(
        id = "dawn_songbirds",
        title = "Dawn Songbirds",
        subtitle = "Robin and warbler melodies at first light",
        category = SoundCategory.ANIMALS,
        acousticNote = "Bright melodic morning chirps",
        habitat = AnimalHabitat.BIRDS
    ),
    MEADOW_DOVES(
        id = "meadow_doves",
        title = "Morning Doves & Breeze",
        subtitle = "Warm dove coos across a sunlit valley",
        category = SoundCategory.ANIMALS,
        acousticNote = "Soft harmonic cooing phrases",
        habitat = AnimalHabitat.BIRDS
    ),
    WOODLAND_OWL(
        id = "woodland_owl",
        title = "Woodland Owl & Leaves",
        subtitle = "Quiet forest hoots in early predawn stillness",
        category = SoundCategory.ANIMALS,
        acousticNote = "Deep velvety predawn calls",
        habitat = AnimalHabitat.BIRDS
    ),
    COASTAL_SEAGULLS(
        id = "coastal_seagulls",
        title = "Coastal Seagulls",
        subtitle = "Circling sea gulls calling over gentle surf",
        category = SoundCategory.ANIMALS,
        acousticNote = "Gliding coastal gull cries & waves",
        habitat = AnimalHabitat.BIRDS
    ),
    FOREST_WOODPECKER(
        id = "forest_woodpecker",
        title = "Forest Woodpecker",
        subtitle = "Rhythmic cedar drumming in tall woodland",
        category = SoundCategory.ANIMALS,
        acousticNote = "Hollow resonant wood taps & pine wind",
        habitat = AnimalHabitat.BIRDS
    ),
    LAKE_LOON(
        id = "lake_loon",
        title = "Northern Lake Loon",
        subtitle = "Peaceful loon wails across misty water",
        category = SoundCategory.ANIMALS,
        acousticNote = "Pure ethereal lake-dawn calls",
        habitat = AnimalHabitat.BIRDS
    ),

    // --- Wild, Forest & Jungle Animals ---
    JUNGLE_MONKEYS(
        id = "jungle_monkeys",
        title = "Rainforest Monkeys",
        subtitle = "Playful canopy calls swaying in banana trees",
        category = SoundCategory.ANIMALS,
        acousticNote = "Lively jungle whoops & lush leaves",
        habitat = AnimalHabitat.WILD_JUNGLE
    ),
    TIMBER_WOLVES(
        id = "timber_wolves",
        title = "Mountain Wolves",
        subtitle = "Distant harmonic wolf howls in pine valleys",
        category = SoundCategory.ANIMALS,
        acousticNote = "Sweeping resonant alpine chorus",
        habitat = AnimalHabitat.WILD_JUNGLE
    ),
    SAVANNAH_ELEPHANTS(
        id = "savannah_elephants",
        title = "Savannah Elephants",
        subtitle = "Warm golden-hour trumpet & low herd rumble",
        category = SoundCategory.ANIMALS,
        acousticNote = "Brassy distant trumpet & savannah breeze",
        habitat = AnimalHabitat.WILD_JUNGLE
    ),
    SAVANNAH_LIONS(
        id = "savannah_lions",
        title = "Dawn Lions",
        subtitle = "Deep majestic rumbles across wide plains",
        category = SoundCategory.ANIMALS,
        acousticNote = "Low resonant sunrise roars",
        habitat = AnimalHabitat.WILD_JUNGLE
    ),
    JUNGLE_PARROTS(
        id = "jungle_parrots",
        title = "Tropical Parrots",
        subtitle = "Cheerful macaws waking in the rainforest",
        category = SoundCategory.ANIMALS,
        acousticNote = "Bright harmonic squawks & canopy mist",
        habitat = AnimalHabitat.WILD_JUNGLE
    ),

    // --- Water, Pond & Meadow Insects ---
    BROOK_CRICKETS(
        id = "brook_crickets",
        title = "Brook & Meadow Crickets",
        subtitle = "Babbling stream with gentle twilight chorus",
        category = SoundCategory.ANIMALS,
        acousticNote = "Layered brook & soft cricket trills",
        habitat = AnimalHabitat.WATER_BUGS
    ),
    POND_FROGS(
        id = "pond_frogs",
        title = "Twilight Pond Frogs",
        subtitle = "Bullfrogs & spring peepers by lily pads",
        category = SoundCategory.ANIMALS,
        acousticNote = "Deep croaks & bright peeper chirps",
        habitat = AnimalHabitat.WATER_BUGS
    ),
    OCEAN_WHALES(
        id = "ocean_whales",
        title = "Deep Ocean Whales",
        subtitle = "Serene humpback whale songs drifting deep",
        category = SoundCategory.ANIMALS,
        acousticNote = "Slow gliding underwater harmonies",
        habitat = AnimalHabitat.WATER_BUGS
    ),
    PLAYFUL_DOLPHINS(
        id = "playful_dolphins",
        title = "Bay Dolphins",
        subtitle = "Joyful dolphin whistles & sunlit splashes",
        category = SoundCategory.ANIMALS,
        acousticNote = "Bright swooping whistles & sea shimmer",
        habitat = AnimalHabitat.WATER_BUGS
    ),
    SUMMER_CICADAS(
        id = "summer_cicadas",
        title = "Summer Cicadas",
        subtitle = "Sun-warmed rhythmic cicada waves in oaks",
        category = SoundCategory.ANIMALS,
        acousticNote = "Warm shimmering high-summer chorus",
        habitat = AnimalHabitat.WATER_BUGS
    ),
    WILD_BEES(
        id = "wild_bees",
        title = "Wildflower Honeybees",
        subtitle = "Gentle meadow hum of bees in clover",
        category = SoundCategory.ANIMALS,
        acousticNote = "Soothing warm harmonic meadow buzz",
        habitat = AnimalHabitat.WATER_BUGS
    );

    companion object {
        fun fromId(id: String): NaturalSound = entries.firstOrNull { it.id == id } ?: DAWN_SONGBIRDS
    }
}

enum class SmartSnoozeMode(val title: String, val description: String) {
    COZY_WEATHER(
        title = "Cozy Weather",
        description = "Adds extra gentle snooze minutes on rainy, snowy, or chilly mornings."
    ),
    COMMUTE_SAFE(
        title = "Commute Safe",
        description = "Shortens snooze during storms or snow so you leave with extra travel time."
    );

    companion object {
        fun fromName(name: String?): SmartSnoozeMode =
            entries.firstOrNull { it.name == name } ?: COZY_WEATHER
    }
}

enum class AmbientThemeStyle(val title: String) {
    OLED_NOIR("Pure OLED"),
    CELESTIAL_TWILIGHT("Twilight"),
    WARM_AMBER("Night Amber");

    companion object {
        fun fromName(name: String?): AmbientThemeStyle =
            entries.firstOrNull { it.name == name } ?: CELESTIAL_TWILIGHT
    }
}

@Entity(tableName = "custom_ringtones")
data class CustomRingtoneEntity(
    @PrimaryKey val id: String, // e.g. "custom:<uuid>"
    val title: String,
    val filePath: String,
    val addedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "Morning Wakeup",
    val isEnabled: Boolean = true,
    val durationSeconds: Int = DEFAULT_ALARM_DURATION_SECONDS,
    val soundId: String = NaturalSound.DAWN_SONGBIRDS.id,
    val smartSnoozeEnabled: Boolean = true,
    val weatherVolumeEnabled: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val repeatDaysMask: Int = 0, // Bitmask: Sun=1, Mon=2, Tue=4, Wed=8, Thu=16, Fri=32, Sat=64
    val linkedZmanKey: String? = null
) {
    val isCustomSound: Boolean
        get() = soundId.startsWith(CUSTOM_SOUND_PREFIX)

    val naturalSound: NaturalSound
        get() = NaturalSound.fromId(soundId)

    companion object {
        const val DEFAULT_ALARM_DURATION_SECONDS = 10
        const val MIN_DURATION_SECONDS = 1
        const val MAX_DURATION_SECONDS = 600
        const val CUSTOM_SOUND_PREFIX = "custom:"
        val DURATION_PRESETS = listOf(5, 10, 15, 30, 60, 120)
    }
}

data class ActiveAlarmRingState(
    val alarmId: Int = -1,
    val label: String = "Gentle Wakeup",
    val sound: NaturalSound = NaturalSound.DAWN_SONGBIRDS,
    val soundId: String = NaturalSound.DAWN_SONGBIRDS.id,
    val soundTitle: String = NaturalSound.DAWN_SONGBIRDS.title,
    val isCustomRingtone: Boolean = false,
    val totalDurationSeconds: Int = AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS,
    val remainingSeconds: Int = AlarmEntity.DEFAULT_ALARM_DURATION_SECONDS,
    val currentVolumePercent: Int = 20,
    val targetPeakVolumePercent: Int = 55,
    val smartSnoozeMinutes: Int = 8,
    val smartSnoozeReason: String = "",
    val weatherSummary: String = "",
    val isRinging: Boolean = false,
    val isTestPreview: Boolean = false
)
