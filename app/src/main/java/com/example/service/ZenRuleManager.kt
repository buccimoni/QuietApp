package com.example.service

import android.app.AutomaticZenRule
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.service.notification.Condition
import android.service.notification.ZenPolicy
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.data.DndMode

/**
 * Manages Do Not Disturb cleanly across Android versions.
 *
 * On Android 15 (API 35)+, targetSdk 35+ apps no longer own global DND state via
 * `setInterruptionFilter()` (the OS wraps legacy calls in an implicit rule that can
 * fail to deactivate cleanly). Using an explicit `AutomaticZenRule` with
 * `setAutomaticZenRuleState(..., STATE_TRUE / STATE_FALSE)` guarantees deterministic
 * activation and deactivation without interfering with the user's own DND rules.
 */
class ZenRuleManager(private val context: Context) {

    private val notificationManager: NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private val conditionUri: Uri = Uri.Builder()
        .scheme(Condition.SCHEME)
        .authority(context.packageName)
        .appendPath("quiet_app_rule")
        .build()

    @Volatile
    private var cachedRuleId: String? = null

    @Volatile
    private var isRuleActiveInMemory: Boolean = false

    @Volatile
    private var lastAppliedMode: DndMode? = null

    fun activate(mode: DndMode): Boolean {
        val nm = notificationManager ?: return false
        if (!PermissionHelper.hasDndPolicyAccess(context)) return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val handled = runCatching { activateZenRuleApi35(nm, mode) }.getOrDefault(false)
            if (handled) {
                isRuleActiveInMemory = true
                return true
            }
        }

        // Legacy fallback (API 24..34, or if user disabled our AutomaticZenRule in Settings)
        return runCatching {
            nm.setInterruptionFilter(mode.interruptionFilter)
            isRuleActiveInMemory = true
            true
        }.getOrDefault(false)
    }

    fun deactivate(restorePreviousFilter: Boolean, previousFilter: Int) {
        val nm = notificationManager ?: return
        if (!PermissionHelper.hasDndPolicyAccess(context)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            val ruleId = findOwnRuleId(nm)
            if (ruleId != null) {
                runCatching {
                    val condition = Condition(
                        conditionUri,
                        "待機中",
                        Condition.STATE_FALSE
                    )
                    nm.setAutomaticZenRuleState(ruleId, condition)
                }
            }
        }

        if (restorePreviousFilter) {
            val targetRestore = if (previousFilter == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
                NotificationManager.INTERRUPTION_FILTER_ALL
            } else {
                previousFilter
            }
            // Only force legacy restore on API < 35 or if the system filter is still restricted
            // after deactivating our own rule.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                runCatching { nm.setInterruptionFilter(targetRestore) }
            } else if (targetRestore == NotificationManager.INTERRUPTION_FILTER_ALL &&
                nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
            ) {
                runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
            }
        }

        isRuleActiveInMemory = false
    }

    fun isRuleCurrentlyActive(): Boolean = isRuleActiveInMemory

    fun isOwnRuleActiveInSystem(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return false
        val nm = notificationManager ?: return false
        val id = findOwnRuleId(nm) ?: return false
        val rule = runCatching { nm.getAutomaticZenRule(id) }.getOrNull() ?: return false
        return rule.isEnabled &&
            runCatching { nm.getAutomaticZenRuleState(id) == Condition.STATE_TRUE }
                .getOrDefault(false)
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun activateZenRuleApi35(nm: NotificationManager, mode: DndMode): Boolean {
        val existingId = findOwnRuleId(nm)
        val rule = buildZenRule(mode)

        val ruleId = if (existingId == null) {
            nm.addAutomaticZenRule(rule)
        } else {
            val existingRule = nm.getAutomaticZenRule(existingId)
            // Respect user disabling our rule inside system Settings
            if (existingRule != null && !existingRule.isEnabled) {
                return false
            }
            if (lastAppliedMode != mode) {
                nm.updateAutomaticZenRule(existingId, rule)
            }
            existingId
        } ?: return false

        cachedRuleId = ruleId
        lastAppliedMode = mode
        val condition = Condition(
            conditionUri,
            context.getString(mode.labelRes),
            Condition.STATE_TRUE
        )
        nm.setAutomaticZenRuleState(ruleId, condition)
        return true
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun findOwnRuleId(nm: NotificationManager): String? {
        cachedRuleId?.let { id ->
            val existing = runCatching { nm.getAutomaticZenRule(id) }.getOrNull()
            if (existing != null && existing.conditionId == conditionUri) {
                return id
            }
        }
        val matched = runCatching {
            nm.automaticZenRules.entries.firstOrNull { (_, rule) ->
                rule.conditionId == conditionUri
            }?.key
        }.getOrNull()
        cachedRuleId = matched
        return matched
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun buildZenRule(mode: DndMode): AutomaticZenRule {
        val policy = when (mode) {
            DndMode.PRIORITY -> ZenPolicy.Builder()
                .allowAlarms(true)
                .allowMedia(true)
                .allowCalls(ZenPolicy.PEOPLE_TYPE_STARRED)
                .allowMessages(ZenPolicy.PEOPLE_TYPE_STARRED)
                .allowRepeatCallers(true)
                .build()

            DndMode.ALARMS -> ZenPolicy.Builder()
                .allowAlarms(true)
                .allowMedia(true)
                .allowCalls(ZenPolicy.PEOPLE_TYPE_NONE)
                .allowMessages(ZenPolicy.PEOPLE_TYPE_NONE)
                .allowRepeatCallers(false)
                .allowReminders(false)
                .allowEvents(false)
                .allowSystem(false)
                .build()

            DndMode.NONE -> ZenPolicy.Builder()
                .disallowAllSounds()
                .build()
        }

        return AutomaticZenRule.Builder(RULE_NAME, conditionUri)
            .setType(AutomaticZenRule.TYPE_OTHER)
            .setInterruptionFilter(mode.interruptionFilter)
            .setZenPolicy(policy)
            .setEnabled(true)
            .setConfigurationActivity(ComponentName(context, MainActivity::class.java))
            .setTriggerDescription("QuietAppの対象アプリ起動中のみ自動ON")
            .build()
    }

    companion object {
        private const val RULE_NAME = "QuietApp"
    }
}
