package de.mm20.launcher2.ui.launcher.widgets.clock.parts

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.icu.text.DateFormat
import android.icu.util.ULocale
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import de.mm20.launcher2.ktx.tryStartActivity
import de.mm20.launcher2.ui.base.LocalDate
import de.mm20.launcher2.ui.locals.LocalCalendarSystems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.*

class DatePartProvider : PartProvider {
    override fun getRanking(context: Context): Flow<Int> = flow {
        emit(1)
    }

    @Composable
    override fun Component(compactLayout: Boolean) {
        val dayKey = LocalDate.current
        val verticalLayout = !compactLayout
        val context = LocalContext.current

        val calendars = LocalCalendarSystems.current

        val primaryCal = calendars.first()
        val secondaryCal = calendars.getOrNull(1)
        val locale = ULocale.getDefault()

        val date = remember(dayKey) { Date(System.currentTimeMillis()) }
        val formattedPrimary = remember(dayKey, primaryCal, locale, verticalLayout, secondaryCal) {
            if (verticalLayout) {
                DateFormat.getInstanceForSkeleton(primaryCal, "EEEE, MMMM d, yyyy", locale).format(date)
            } else if (secondaryCal == null) {
                val line1 = DateFormat.getInstanceForSkeleton(primaryCal, "EEEE", locale).format(date)
                val line2 = DateFormat.getInstanceForSkeleton(primaryCal, "MMMM d", locale).format(date)
                "$line1\n$line2"
            } else {
                DateFormat.getInstanceForSkeleton(primaryCal, "E MMMM d", locale).format(date)
            }
        }
        val formattedSecondary = remember(dayKey, secondaryCal, locale, verticalLayout) {
            if (secondaryCal == null) null
            else if (verticalLayout) {
                DateFormat.getInstanceForSkeleton(secondaryCal, "MMMM dd, yyyy", locale).format(date)
            } else {
                DateFormat.getInstanceForSkeleton(secondaryCal, "MMMM d", locale).format(date)
            }
        }

        TextButton(
            colors = ButtonDefaults.textButtonColors(
                contentColor = LocalContentColor.current
            ),
            onClick = {
                val startMillis = System.currentTimeMillis()
                val builder = CalendarContract.CONTENT_URI.buildUpon()
                builder.appendPath("time")
                ContentUris.appendId(builder, startMillis)
                val intent = Intent(Intent.ACTION_VIEW)
                    .setData(builder.build())
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                context.tryStartActivity(intent)
            }) {
            if (verticalLayout) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = formattedPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (formattedSecondary != null) {
                        Text(
                            text = formattedSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalContentColor.current.copy(
                                LocalContentColor.current.alpha * 0.7f
                            )
                        )
                    }
                }
            } else {
                if (formattedSecondary == null) {
                    Text(
                        text = formattedPrimary,
                        lineHeight = 1.2.em,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Medium,
                        )
                    )
                } else {
                    Column {
                        Text(
                            text = formattedPrimary,
                            lineHeight = 1.2.em,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = formattedSecondary,
                            lineHeight = 1.2.em,
                            style = MaterialTheme.typography.labelLarge,
                            color = LocalContentColor.current.copy(
                                LocalContentColor.current.alpha * 0.7f
                            )
                        )
                    }
                }
            }
        }
    }

}