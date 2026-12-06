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

package com.am.stbus.domain.usecases.favourites

import com.am.stbus.data.models.BusLine
import com.am.stbus.data.models.busstop.BusStop
import com.am.stbus.domain.repositories.FavouritesRepository
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException

class RemoveFavouriteUseCase(
    private val favouritesRepository: FavouritesRepository
) {
    suspend fun run(busStop: BusStop): Result<Unit> = wrap {
        favouritesRepository.removeBusStop(busStop)
    }

    suspend fun run(busLine: BusLine): Result<Unit> = wrap {
        favouritesRepository.removeBusLine(busLine)
    }

    private inline fun wrap(block: () -> Unit): Result<Unit> {
        return try {
            Result.success(block())
        } catch (exp: CancellationException) {
            throw exp
        } catch (exp: Exception) {
            Timber.wtf(t = exp, message = "RemoveFavouriteUseCase failed")
            Result.failure(exp)
        }
    }
}
