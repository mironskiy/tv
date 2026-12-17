package ru.dolyatv.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.text.NumberFormat
import java.util.Locale

class SalesWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            manager.getAppWidgetIds(ComponentName(context, SalesWidget::class.java))
                .forEach { update(context, manager, it) }
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "RU"))
            val monthTotal = SalesData.totals(context).sum()
            val weekTotal = SalesData.weekTotal(context)
            val views = RemoteViews(context.packageName, R.layout.widget)

            views.setTextViewText(R.id.widget_month, "Месяц: ${formatter.format(monthTotal)} ₽")
            views.setTextViewText(R.id.widget_week, "Неделя: ${formatter.format(weekTotal)} ₽")

            // Нажатие на бренд открывает компактный ввод суммы с кнопками «Добавить» и «Отнять».
            listOf(
                R.id.widget_hisense to 2,
                R.id.widget_haier to 1,
                R.id.widget_levak to 0
            ).forEach { (viewId, brandIndex) ->
                val intent = Intent(context, WidgetEntryActivity::class.java)
                    .putExtra(WidgetEntryActivity.EXTRA_BRAND_INDEX, brandIndex)
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    710 + brandIndex,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(viewId, pendingIntent)
            }

            val openIntent = PendingIntent.getActivity(
                context,
                700,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_open, openIntent)
            manager.updateAppWidget(id, views)
        }
    }
}
