@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.preference

import android.content.Context

open class Preference(val context: Context) {
    var key: String = ""
    var title: CharSequence? = null
    var summary: CharSequence? = null
    var isEnabled: Boolean = true
    var isVisible: Boolean = true
    var isPersistent: Boolean = true
    var defaultValue: Any? = null
    var summaryProvider: SummaryProvider<Preference>? = null
    var onPreferenceChangeListener: OnPreferenceChangeListener? = null
    var onPreferenceClickListener: OnPreferenceClickListener? = null

    fun callChangeListener(newValue: Any?): Boolean {
        return onPreferenceChangeListener?.onPreferenceChange(this, newValue) ?: true
    }

    fun interface OnPreferenceChangeListener {
        fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean
    }

    fun interface OnPreferenceClickListener {
        fun onPreferenceClick(preference: Preference): Boolean
    }

    fun interface SummaryProvider<T : Preference> {
        fun provideSummary(preference: T): CharSequence?
    }
}

open class PreferenceGroup(context: Context) : Preference(context) {
    val preferences: MutableList<Preference> = mutableListOf()

    fun addPreference(preference: Preference): Boolean {
        return preferences.add(preference)
    }

    fun removePreference(preference: Preference): Boolean {
        return preferences.remove(preference)
    }

    val preferenceCount: Int get() = preferences.size

    fun getPreference(index: Int): Preference = preferences[index]
}

class PreferenceScreen(context: Context) : PreferenceGroup(context)

open class TwoStatePreference(context: Context) : Preference(context) {
    var isChecked: Boolean = false
    var summaryOn: CharSequence? = null
    var summaryOff: CharSequence? = null
}

class CheckBoxPreference(context: Context) : TwoStatePreference(context)

class SwitchPreferenceCompat(context: Context) : TwoStatePreference(context)

open class DialogPreference(context: Context) : Preference(context) {
    var dialogTitle: CharSequence? = null
    var dialogMessage: CharSequence? = null
    var positiveButtonText: CharSequence? = null
    var negativeButtonText: CharSequence? = null
}

class EditTextPreference(context: Context) : DialogPreference(context) {
    var text: String? = null
    var onBindEditTextListener: OnBindEditTextListener? = null

    fun interface OnBindEditTextListener {
        fun onBindEditText(editText: Any)
    }
}

class ListPreference(context: Context) : DialogPreference(context) {
    var entries: Array<CharSequence> = emptyArray()
    var entryValues: Array<CharSequence> = emptyArray()
    var value: String? = null
}

class MultiSelectListPreference(context: Context) : DialogPreference(context) {
    var entries: Array<CharSequence> = emptyArray()
    var entryValues: Array<CharSequence> = emptyArray()
    var values: Set<String> = emptySet()
}
