package com.tripfair.app.ui.screens.sos

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.tripfair.app.R

/** A public emergency number shown as a quick-call tile on the SOS screen. */
data class Hotline(val number: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int)

/** Vietnam's national emergency numbers: police, ambulance, fire. */
val EmergencyHotlines = listOf(
    Hotline("113", R.string.sos_police, R.drawable.ic_shield),
    Hotline("115", R.string.sos_ambulance, R.drawable.ic_ambulance),
    Hotline("114", R.string.sos_fire, R.drawable.ic_flame),
)

/** Relations offered when saving an emergency contact; the chosen text is stored as is. */
val ContactRelations = listOf("Gia đình", "Bạn bè", "Đồng nghiệp", "Khác")
