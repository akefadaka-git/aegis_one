package org.akefadaka.aegis

import android.app.admin.DeviceAdminReceiver

/**
 * User-activated local anti-theft lock capability.
 * The receiver requests force-lock only; no wipe, password reset, or remote policy.
 */
class AegisDeviceAdminReceiver : DeviceAdminReceiver()
