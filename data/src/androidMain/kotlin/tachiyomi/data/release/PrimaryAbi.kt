package tachiyomi.data.release

import android.os.Build

actual fun primaryAbi(): String? = Build.SUPPORTED_ABIS.firstOrNull()
