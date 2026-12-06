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

package com.am.stbus.common.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.core.net.toUri
import com.am.stbus.BuildConfig
import com.am.stbus.R
import com.am.stbus.common.Constants.DEVELOPER_EMAIL
import com.am.stbus.common.Constants.PROMET_APP_PACKAGE
import com.am.stbus.common.Constants.PROMET_APP_PLAY_URL
import timber.log.Timber

// Otvara URL u pregledniku; bez rusenja ako nema aplikacije koja ga moze otvoriti
fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (exp: ActivityNotFoundException) {
        Timber.w(exp, "No app for url")
        Toast.makeText(this, R.string.error_no_app_for_link, Toast.LENGTH_SHORT).show()
    } catch (exp: Exception) {
        Timber.w(exp, "Can't open url")
        Toast.makeText(this, R.string.error_no_app_for_link, Toast.LENGTH_SHORT).show()
    }
}

fun Context.sendEmail(to: String, subject: String, body: String = "") {
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        if (body.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, body)
    }
    try {
        startActivity(intent)
    } catch (exp: ActivityNotFoundException) {
        Timber.w(exp, "No email app")
        Toast.makeText(this, getString(R.string.error_no_email_app, to), Toast.LENGTH_LONG).show()
    }
}

// Mail za prijavu greske, s verzijom aplikacije i uredajem da ih korisnik ne mora pisati.
// details: npr. "Linija: 3 Kampus" s ekrana greske
fun Context.reportBug(details: String = "") {
    val body = buildString {
        append(getString(R.string.report_bug_email_body))
        append("\n\n\n---\n")
        if (details.isNotBlank()) append("$details\n")
        append("Split Bus ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n")
        append("${Build.MANUFACTURER} ${Build.MODEL}\n")
        append("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
    }
    sendEmail(
        to = DEVELOPER_EMAIL,
        subject = getString(R.string.report_bug_email_subject),
        body = body
    )
}

// Promet Split aplikacija (karte, korisnicki racun); ako nije instalirana, Google Play
fun Context.openPrometApp() {
    val launchIntent = packageManager.getLaunchIntentForPackage(PROMET_APP_PACKAGE)
    if (launchIntent != null) {
        try {
            startActivity(launchIntent)
            return
        } catch (exp: ActivityNotFoundException) {
            Timber.w(exp, "Can't launch Promet app")
        }
    }
    try {
        startActivity(
            Intent(Intent.ACTION_VIEW, "market://details?id=$PROMET_APP_PACKAGE".toUri())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (exp: ActivityNotFoundException) {
        // Nema Play trgovine (npr. emulator bez Googlea)
        openUrl(PROMET_APP_PLAY_URL)
    }
}

fun Context.shareText(subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        startActivity(Intent.createChooser(intent, null))
    } catch (exp: ActivityNotFoundException) {
        Timber.w(exp, "No app for share")
    }
}
