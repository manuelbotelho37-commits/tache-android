package fr.manu.tache

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Locale

class ReminderAlertActivity : AppCompatActivity() {

    companion object {
        const val ACTION_CLOSE = "fr.manu.tache.ACTION_CLOSE"
        const val EXTRA_ASK_DONE = "ASK_DONE"
    }

    private var taskId = -1
    private var mainButtons: LinearLayout? = null
    private var confirmBox: LinearLayout? = null
    private var busy = false

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.getIntExtra("TASK_ID", -2) == taskId) finish()
        }
    }

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun rounded(fill: Int, radiusDp: Int, strokeColor: Int = 0, strokeDp: Int = 0): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(fill)
        d.cornerRadius = dp(radiusDp).toFloat()
        if (strokeDp > 0) d.setStroke(dp(strokeDp), strokeColor)
        return d
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        )

        taskId = intent.getIntExtra("TASK_ID", -1)
        val task = TaskStore.get(this, taskId)
        if (task == null || task.done) {
            finish()
            return
        }

        val gold = Color.parseColor("#E2C275")
        val navy = Color.parseColor("#0C0C0E")
        val cardColor = Color.parseColor("#17171A")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(navy)
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = rounded(cardColor, 24)
            setPadding(dp(24), dp(32), dp(24), dp(24))
        }

        val label = TextView(this).apply {
            text = "RAPPEL · " + SimpleDateFormat("HH:mm", Locale.FRANCE).format(task.time)
            textSize = 14f
            setTextColor(gold)
            typeface = Look.sansBold(this@ReminderAlertActivity)
            letterSpacing = 0.1f
            gravity = Gravity.CENTER
        }
        card.addView(label)

        val title = TextView(this).apply {
            text = task.title
            textSize = 28f
            setTextColor(Color.parseColor("#F3EAD6"))
            typeface = Look.serifBold(this@ReminderAlertActivity)
            gravity = Gravity.CENTER
        }
        card.addView(
            title,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16); bottomMargin = dp(32) }
        )

        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        val later = Button(this).apply {
            text = "Plus tard"
            isAllCaps = false
            textSize = 18f
            setTextColor(gold)
            background = rounded(Color.TRANSPARENT, 16, gold, 2)
            setOnClickListener {
                ReminderActionReceiver.handle(
                    this@ReminderAlertActivity, taskId, ReminderActionReceiver.ACTION_SNOOZE
                )
                finish()
            }
        }
        val done = Button(this).apply {
            text = "Fait"
            isAllCaps = false
            textSize = 18f
            typeface = Look.sansBold(this@ReminderAlertActivity)
            setTextColor(navy)
            background = Look.goldFill(dp(16).toFloat())
            setOnClickListener { showConfirm(true) }
        }
        buttons.addView(
            later,
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) }
        )
        buttons.addView(
            done,
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { leftMargin = dp(8) }
        )
        card.addView(
            buttons,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        mainButtons = buttons

        // Question de confirmation, cachée tant qu'on n'a pas appuyé sur « Fait »
        val repeating = Reminders.isRepeating(task.repeat)
        val confirm = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = View.GONE
        }
        val question = TextView(this).apply {
            text = if (repeating)
                "Es-tu sûr d'avoir fini ?\nLa tâche reviendra à la prochaine date."
            else
                "Es-tu sûr de vouloir supprimer la tâche ?"
            textSize = 18f
            setTextColor(Color.parseColor("#F3EAD6"))
            typeface = Look.sans(this@ReminderAlertActivity)
            gravity = Gravity.CENTER
        }
        confirm.addView(
            question,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) }
        )
        val confirmButtons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val cancel = Button(this).apply {
            text = "Annuler"
            isAllCaps = false
            textSize = 18f
            setTextColor(gold)
            background = rounded(Color.TRANSPARENT, 16, gold, 2)
            setOnClickListener { showConfirm(false) }
        }
        val yes = Button(this).apply {
            text = if (repeating) "Oui" else "Oui, supprimer"
            isAllCaps = false
            textSize = 18f
            typeface = Look.sansBold(this@ReminderAlertActivity)
            setTextColor(navy)
            background = Look.goldFill(dp(16).toFloat())
            setOnClickListener { confirmed(repeating) }
        }
        confirmButtons.addView(
            cancel,
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { rightMargin = dp(8) }
        )
        confirmButtons.addView(
            yes,
            LinearLayout.LayoutParams(0, dp(64), 1f).apply { leftMargin = dp(8) }
        )
        confirm.addView(
            confirmButtons,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        card.addView(
            confirm,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        confirmBox = confirm

        root.addView(
            card,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(root)

        ContextCompat.registerReceiver(
            this,
            closeReceiver,
            IntentFilter(ACTION_CLOSE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        // Venu du bouton « Fait » de la notification : on pose directement la question
        if (intent.getBooleanExtra(EXTRA_ASK_DONE, false)) showConfirm(true)
    }

    private fun showConfirm(show: Boolean) {
        mainButtons?.visibility = if (show) View.GONE else View.VISIBLE
        confirmBox?.visibility = if (show) View.VISIBLE else View.GONE
    }

    /** « Oui » : tâche simple → sauvegarde puis suppression ; tâche répétée → prochaine date. */
    private fun confirmed(repeating: Boolean) {
        if (busy) return
        busy = true
        val app = applicationContext
        val id = taskId
        if (repeating) {
            ReminderActionReceiver.handle(app, id, ReminderActionReceiver.ACTION_DONE)
            finish()
            return
        }
        Thread {
            AutoBackup.runNow(app)
            runOnUiThread {
                ReminderActionReceiver.handle(app, id, ReminderActionReceiver.ACTION_DELETE)
                finish()
            }
        }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val newId = intent.getIntExtra("TASK_ID", -1)
        if (newId != taskId) {
            try { unregisterReceiver(closeReceiver) } catch (e: Exception) { }
            recreate()
        } else if (intent.getBooleanExtra(EXTRA_ASK_DONE, false)) {
            showConfirm(true)
        }
    }

    override fun onDestroy() {
        try { unregisterReceiver(closeReceiver) } catch (e: Exception) { }
        super.onDestroy()
    }
}
