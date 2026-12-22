package com.example.ui.utils

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.domain.model.WhatsAppOrderFormatter

sealed interface WhatsAppLaunchResult {
    data class Launched(val viaPackage: String?) : WhatsAppLaunchResult
    data class Unavailable(val webUrl: String, val message: String) : WhatsAppLaunchResult
    data object InvalidPhone : WhatsAppLaunchResult
    data class Failed(val reason: String, val message: String) : WhatsAppLaunchResult
}

object WhatsAppLauncher {
    private const val PKG_WHATSAPP = "com.whatsapp"
    private const val PKG_WHATSAPP_BUSINESS = "com.whatsapp.w4b"

    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        return listOf(PKG_WHATSAPP, PKG_WHATSAPP_BUSINESS).firstOrNull { pkg ->
            isPackageInstalled(pm, pkg)
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, 0)
        }
        true
    }.getOrDefault(false)

    /**
     * Opens WhatsApp (or WhatsApp Business if installed) with a strictly URL-encoded
     * `api.whatsapp.com/send` order request message.
     *
     * Does NOT confirm the order — the buyer must manually press Send in WhatsApp.
     */
    fun launchOrderMessage(
        context: Context,
        rawSellerPhone: String,
        message: String
    ): WhatsAppLaunchResult {
        val encodedUrl = WhatsAppOrderFormatter.buildWhatsAppUrl(rawSellerPhone, message)
            ?: return WhatsAppLaunchResult.InvalidPhone
        val uri = Uri.parse(encodedUrl)
        val installedPkg = findInstalledWhatsAppPackage(context)

        if (installedPkg != null) {
            val directIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(installedPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(directIntent)
                return WhatsAppLaunchResult.Launched(viaPackage = installedPkg)
            } catch (_: ActivityNotFoundException) {
                // Fall through to generic HTTPS browser fallback check below.
            } catch (e: Exception) {
                return WhatsAppLaunchResult.Failed(
                    reason = e.localizedMessage ?: "Unable to launch WhatsApp.",
                    message = message
                )
            }
        }

        // Neither native WhatsApp nor WhatsApp Business was found — report Unavailable so UI can
        // offer Copy Message and optional browser handoff without pretending the message was sent.
        return WhatsAppLaunchResult.Unavailable(webUrl = encodedUrl, message = message)
    }

    fun openWebFallback(context: Context, webUrl: String): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun launchSms(context: Context, rawPhone: String, message: String): Boolean {
        val cleanDigits = com.example.domain.model.OnboardingValidation.normalizeWhatsAppDigits(rawPhone)
        val uri = if (cleanDigits.isNotBlank()) {
            Uri.parse("smsto:+$cleanDigits")
        } else {
            Uri.parse("smsto:")
        }
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("sms:$cleanDigits")).apply {
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun launchDialer(context: Context, rawPhone: String): Boolean {
        val cleanDigits = com.example.domain.model.OnboardingValidation.normalizeWhatsAppDigits(rawPhone)
        if (cleanDigits.isBlank()) return false
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+$cleanDigits")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}

