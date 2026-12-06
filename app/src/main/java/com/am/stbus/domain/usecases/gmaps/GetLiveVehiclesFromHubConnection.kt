/*
 * MIT License
 *
 * Copyright (c) 2013 - 2026 Antonio Marin
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.am.stbus.domain.usecases.gmaps

import com.microsoft.signalr.HubConnection
import com.microsoft.signalr.HubConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Upravlja SignalR vezom za vozila uzivo. Koin single, kao i [HubConnection].
 *
 * - Handler za "ReceiveVehicleData" registrira se samo jednom (ranije se dodavao pri svakom start-u).
 * - start/stop se izvrsavaju jedan po jedan, redom kojim su pozvani, na app scope-u,
 *   pa ih ne prekida gasenje ViewModela i ne mogu se preklopiti (npr. stop pa odmah start).
 * - Svaki korak uskladi stvarno stanje veze sa zeljenim ([shouldBeConnected]),
 *   pa visestruki start/stop pozivi nisu problem.
 */
class GetLiveVehiclesFromHubConnection(
    private val hubConnection: HubConnection,
    private val appScope: CoroutineScope
) {

    @OptIn(ExperimentalCoroutinesApi::class)
    private val serialDispatcher = Dispatchers.IO.limitedParallelism(1)

    @Volatile
    private var onData: ((VehicleData) -> Unit)? = null

    // Tko je zadnji pozvao start(); stop() od nekog drugog (npr. stari ViewModel koji se
    // gasi nakon sto se karta ponovno otvorila) se ignorira
    @Volatile
    private var owner: Any? = null

    @Volatile
    private var shouldBeConnected = false

    init {
        hubConnection.on("ReceiveVehicleData", { vehicle ->
            onData?.invoke(vehicle)
        }, VehicleData::class.java)

        hubConnection.onClosed { error ->
            Timber.d("SignalR: closed, error=$error")
        }
    }

    @Synchronized
    fun start(owner: Any, onData: (VehicleData) -> Unit) {
        this.owner = owner
        this.onData = onData
        shouldBeConnected = true
        syncConnection()
    }

    @Synchronized
    fun stop(owner: Any) {
        if (this.owner !== owner) return
        this.owner = null
        onData = null
        shouldBeConnected = false
        syncConnection()
    }

    private fun syncConnection() {
        appScope.launch(serialDispatcher) {
            val state = hubConnection.connectionState
            try {
                if (shouldBeConnected && state == HubConnectionState.DISCONNECTED) {
                    hubConnection.start().blockingAwait()
                    Timber.d("SignalR: started")
                } else if (!shouldBeConnected && state != HubConnectionState.DISCONNECTED) {
                    hubConnection.stop().blockingAwait()
                    Timber.d("SignalR: stopped")
                }
            } catch (e: Exception) {
                Timber.wtf("SignalR: sync failed (shouldBeConnected=$shouldBeConnected, state=$state) $e")
            }
        }
    }
}

data class VehicleData(
    val id: Long,
    val timestamp: String,
    val name: String,
    val garageNumber: String,
    val vehicleStatus: Int,
    val latitude: Double,
    val longitude: Double
)
