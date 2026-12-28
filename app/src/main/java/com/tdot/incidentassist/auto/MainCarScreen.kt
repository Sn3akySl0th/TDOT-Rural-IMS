package com.tdot.incidentassist.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template

class MainCarScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val list = ItemList.Builder()
            .addItem(
                Row.Builder()
                    .setTitle("SmartWay Incidents")
                    .addText("Live TDOT events and closures")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(SmartWayEventsCarScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Saved Incident Stops")
                    .addText("Recent stops with quick navigate")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(LogStopsCarScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Tagged Vehicles (48h)")
                    .addText("Check active & overdue abandoned tags")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(TaggedVehiclesCarScreen(carContext))
                    }
                    .build()
            )
            .addItem(
                Row.Builder()
                    .setTitle("Patrol HUD (Mile Marker)")
                    .addText("Route, MM, speed, turnaround & weather")
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(GpsMileMarkerCarScreen(carContext))
                    }
                    .build()
            )
            .build()

        return ListTemplate.Builder()
            .setTitle("TDOT Rural IMS")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(list)
            .build()
    }
}
