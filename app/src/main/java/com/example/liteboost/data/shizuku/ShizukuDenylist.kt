package com.example.liteboost.data.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager

object ShizukuDenylist {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z0-9_]+(\\.[a-zA-Z0-9_]+)+$")

    /**
     * Critical OS, telephony, launcher-core, keyboard, security, and GMS packages
     * that must NEVER be disabled via Shizuku pm disable-user.
     */
    val CORE_DENYLIST: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.providers.settings",
        "com.android.providers.contacts",
        "com.android.providers.media",
        "com.android.providers.media.module",
        "com.android.mms",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.google.android.webview",
        "com.android.webview",
        "com.android.inputmethod.latin",
        "com.google.android.inputmethod.latin",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.keychain",
        "com.android.shell",
        "com.android.bluetooth",
        "com.android.wifi",
        "com.android.networkstack",
        "com.google.android.networkstack",
        SHIZUKU_PACKAGE
    )

    fun isValidPackageName(packageName: String): Boolean {
        return packageName.isNotBlank() &&
            packageName.length <= 255 &&
            PACKAGE_NAME_REGEX.matches(packageName)
    }

    fun resolveDynamicProtectedPackages(context: Context): Map<String, String> {
        val protected = LinkedHashMap<String, String>()
        protected[context.packageName] = "LiteBoost (this app)"

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val defaultLauncherPkg = runCatching {
            context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
        }.getOrNull()
        if (!defaultLauncherPkg.isNullOrBlank() && defaultLauncherPkg != "android") {
            protected[defaultLauncherPkg] = "Default Launcher"
        }

        val defaultIme = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.let { ComponentName.unflattenFromString(it)?.packageName }
        }.getOrNull()
        if (!defaultIme.isNullOrBlank()) {
            protected[defaultIme] = "Default Keyboard (IME)"
        }

        val defaultDialer = runCatching {
            val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage
        }.getOrNull()
        if (!defaultDialer.isNullOrBlank()) {
            protected[defaultDialer] = "Default Phone / Dialer"
        }

        val defaultSms = runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)
        }.getOrNull()
        if (!defaultSms.isNullOrBlank()) {
            protected[defaultSms] = "Default SMS App"
        }

        return protected
    }

    fun checkProtection(
        packageName: String,
        dynamicProtected: Map<String, String> = emptyMap()
    ): String? {
        if (!isValidPackageName(packageName)) {
            return "Invalid package identifier"
        }
        if (packageName in CORE_DENYLIST) {
            return "Protected critical system package"
        }
        return dynamicProtected[packageName]
    }
}
