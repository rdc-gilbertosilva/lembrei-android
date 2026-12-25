package br.com.lembrei.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent

class LocationAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError() || event.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return

        event.triggeringGeofences?.forEachIndexed { index, fence ->
            val place = fence.requestId.replace("_", " ")
            NotificationHelper.showNearby(
                context,
                place,
                "verificar sua tarefa relacionada a este local",
                4100 + index
            )
        }
    }
}
