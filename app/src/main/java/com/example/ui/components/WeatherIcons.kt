package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Agriculture
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CrueltyFree
import androidx.compose.material.icons.rounded.EmojiNature
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.Forest
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Grass
import androidx.compose.material.icons.rounded.Hive
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Sailing
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.model.NaturalSound
import com.example.model.WeatherConditionCategory

fun weatherIcon(category: WeatherConditionCategory, isDay: Boolean = true): ImageVector {
    return when (category) {
        WeatherConditionCategory.CLEAR -> if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
        WeatherConditionCategory.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
        WeatherConditionCategory.OVERCAST -> Icons.Rounded.Cloud
        WeatherConditionCategory.FOG -> Icons.Rounded.FilterDrama
        WeatherConditionCategory.DRIZZLE -> Icons.Rounded.Grain
        WeatherConditionCategory.RAIN -> Icons.Rounded.WaterDrop
        WeatherConditionCategory.HEAVY_RAIN -> Icons.Rounded.Water
        WeatherConditionCategory.SNOW -> Icons.Rounded.AcUnit
        WeatherConditionCategory.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    }
}

fun soundIcon(sound: NaturalSound): ImageVector {
    return when (sound) {
        NaturalSound.GENTLE_RAIN -> Icons.Rounded.WaterDrop
        NaturalSound.DISTANT_THUNDER -> Icons.Rounded.Thunderstorm
        NaturalSound.OCEAN_SURF -> Icons.Rounded.Waves
        NaturalSound.ALPINE_WIND -> Icons.Rounded.Air

        // Farm & Pasture
        NaturalSound.PASTURE_COWS -> Icons.Rounded.Grass
        NaturalSound.MEADOW_SHEEP -> Icons.Rounded.CrueltyFree
        NaturalSound.MORNING_ROOSTER -> Icons.Rounded.WbSunny
        NaturalSound.BARNYARD_GOATS -> Icons.Rounded.Agriculture
        NaturalSound.FARM_DUCKS -> Icons.Rounded.Water
        NaturalSound.COUNTRY_HORSE -> Icons.Rounded.Pets
        NaturalSound.FARM_PIGS -> Icons.Rounded.Pets
        NaturalSound.CLUCKING_CHICKENS -> Icons.Rounded.FlutterDash
        NaturalSound.FRIENDLY_DOG -> Icons.Rounded.Pets
        NaturalSound.PURRING_CAT -> Icons.Rounded.Pets

        // Birds
        NaturalSound.DAWN_SONGBIRDS -> Icons.Rounded.WbTwilight
        NaturalSound.MEADOW_DOVES -> Icons.Rounded.FlutterDash
        NaturalSound.WOODLAND_OWL -> Icons.Rounded.NightsStay
        NaturalSound.COASTAL_SEAGULLS -> Icons.Rounded.Sailing
        NaturalSound.FOREST_WOODPECKER -> Icons.Rounded.Forest
        NaturalSound.LAKE_LOON -> Icons.Rounded.Water

        // Wild & Jungle
        NaturalSound.JUNGLE_MONKEYS -> Icons.Rounded.Park
        NaturalSound.TIMBER_WOLVES -> Icons.Rounded.Forest
        NaturalSound.SAVANNAH_ELEPHANTS -> Icons.Rounded.Pets
        NaturalSound.SAVANNAH_LIONS -> Icons.Rounded.WbSunny
        NaturalSound.JUNGLE_PARROTS -> Icons.Rounded.FlutterDash

        // Water & Bugs
        NaturalSound.BROOK_CRICKETS -> Icons.Rounded.BugReport
        NaturalSound.POND_FROGS -> Icons.Rounded.Water
        NaturalSound.OCEAN_WHALES -> Icons.Rounded.Waves
        NaturalSound.PLAYFUL_DOLPHINS -> Icons.Rounded.Waves
        NaturalSound.SUMMER_CICADAS -> Icons.Rounded.EmojiNature
        NaturalSound.WILD_BEES -> Icons.Rounded.Hive
    }
}
