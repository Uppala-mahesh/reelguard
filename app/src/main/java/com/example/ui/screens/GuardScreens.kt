package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.service.ReelTrackerAccessibilityService
import com.example.ui.theme.*
import com.example.util.Permissions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

private enum class GuardTab(val label:String) { TODAY("Today"), HISTORY("History"), LIMITS("Limits"), SETTINGS("Settings") }
private data class AppLedger(val info: ReelRepository.AppInfo, val budget: ReelBudget)
private fun ReelRepository.ledger(counts: List<DailyCountEntity>) = targetApps.map { app ->
    AppLedger(app, ReelBudget(counts.find { it.appPackageName == app.packageName }?.reelCount ?: 0,
        getAppLimit(app.packageName), isAppEnabled(app.packageName)))
}

@Composable fun GuardScaffold(repo: ReelRepository) {
    val p = LocalGuardPalette.current
    var tab by rememberSaveable { mutableStateOf(GuardTab.TODAY) }
    val tracking by repo.isServiceEnabled.collectAsStateWithLifecycle()
    val counts by repo.todayCounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val revision by repo.appPreferencesRevision.collectAsStateWithLifecycle()
    val rows = remember(counts, revision) { repo.ledger(counts) }
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner,context) {
        val observer=LifecycleEventObserver { _, event ->
            if(event == Lifecycle.Event.ON_RESUME) ready = Permissions.isAccessibilityEnabled(context, ReelTrackerAccessibilityService::class.java)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    Column(Modifier.fillMaxSize().background(p.background).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Security, contentDescription = null, tint = p.accent, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(7.dp)); Text("ReelGuard", fontFamily = GuardSans, fontWeight = FontWeight.Bold,
                    color = p.text, fontSize = 16.sp)
            }
            Row(Modifier.clickable { tab = GuardTab.SETTINGS }.padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(if (tracking && ready) p.success else p.faint))
                Spacer(Modifier.width(6.dp))
                SmallCaps(if (!tracking) "PAUSED" else if (!ready) "SETUP NEEDED" else "GUARD ACTIVE", if (tracking && ready) p.success else p.muted)
            }
        }
        Crossfade(targetState = tab, animationSpec = tween(180), modifier = Modifier.weight(1f), label = "guard-tab") { selected ->
            when (selected) {
                GuardTab.TODAY -> TodayPage(repo, rows, tracking, ready, { tab = GuardTab.LIMITS }, { tab = GuardTab.SETTINGS })
                GuardTab.HISTORY -> HistoryPage(repo, rows)
                GuardTab.LIMITS -> LimitsPage(repo, rows)
                GuardTab.SETTINGS -> SettingsPage(repo)
            }
        }
        HorizontalDivider(color = p.line)
        Row(Modifier.fillMaxWidth().background(p.surface).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            GuardTab.entries.forEach { t ->
                val active = tab == t
                Column(Modifier.weight(1f).selectable(selected = active, onClick = { tab = t })
                    .padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(18.dp).height(2.dp).background(if (active) p.accent else Color.Transparent))
                    Spacer(Modifier.height(10.dp))
                    Icon(when(t) { GuardTab.TODAY -> Icons.Outlined.PieChart; GuardTab.HISTORY -> Icons.Outlined.BarChart
                        GuardTab.LIMITS -> Icons.Outlined.Tune; GuardTab.SETTINGS -> Icons.Outlined.Settings },
                        contentDescription = null, tint = if (active) p.text else p.muted, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(4.dp)); Text(t.label, color = if(active) p.text else p.muted,
                        fontFamily = GuardSans, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable private fun SmallCaps(text: String, color: Color = LocalGuardPalette.current.muted) {
    Text(text, color = color, fontFamily = GuardMono, fontSize = 10.sp, letterSpacing = 1.sp)
}
@Composable private fun PageHeading(label: String, title: String, description: String? = null) {
    val p = LocalGuardPalette.current
    SmallCaps(label, p.faint)
    Text(title, fontFamily = p.display, fontSize = 44.sp, lineHeight = 48.sp, color = p.text)
    if (description != null) Text(description, Modifier.padding(top = 7.dp, bottom = 8.dp), color = p.muted, fontFamily = GuardSans, fontSize = 13.sp, lineHeight = 20.sp)
}
@Composable private fun SectionHeader(text: String, action: String? = null, onAction: () -> Unit = {}) {
    val p = LocalGuardPalette.current
    Row(Modifier.fillMaxWidth().padding(top=16.dp,bottom=7.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text,color=p.text,fontFamily=GuardSans,fontWeight=FontWeight.Bold,fontSize=14.sp)
        if(action != null) TextButton(onClick=onAction, contentPadding=PaddingValues(4.dp)) { Text(action,color=p.accent,fontSize=12.sp,fontFamily=GuardSans) }
    }
}
@Composable private fun PageColumn(content:@Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp),
        content=content)
}
@Composable private fun TodayPage(repo: ReelRepository, rows: List<AppLedger>, tracking: Boolean, ready: Boolean, limits: () -> Unit, setup: () -> Unit) {
    val p = LocalGuardPalette.current
    val enabled = rows.filter { it.budget.enabled }
    val used = enabled.sumOf { it.budget.used }
    val limit = enabled.sumOf { it.budget.limit }
    val left = enabled.sumOf { it.budget.remaining }
    val status = ReelBudget(used,limit,true)
    val streak by repo.streakFlow.collectAsStateWithLifecycle(initialValue =0)
    PageColumn {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.Bottom, horizontalArrangement=Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) { PageHeading(if(p.appearance==GuardAppearance.TRACERY) "THE ART OF ATTENTION" else "YOUR ATTENTION, YOURS.","Today.") }
            Text(SimpleDateFormat("EEE\ndd MMM", Locale.getDefault()).format(Date()).uppercase(Locale.getDefault()),
                fontFamily=GuardMono,fontSize=11.sp,color=p.muted,textAlign=TextAlign.End,modifier=Modifier.padding(bottom=6.dp))
        }
        Box(Modifier.fillMaxWidth().padding(top=8.dp), contentAlignment=Alignment.Center) {
            BudgetDial(rows,used,limit,left)
        }
        HorizontalDivider(color=p.line)
        Row(Modifier.fillMaxWidth().padding(vertical=12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text("Budget used",fontFamily=GuardSans,fontSize=13.sp,color=p.muted)
            Text(if(limit>0) "${(used.toLong()*100/limit)}%" else "—",fontFamily=GuardMono,fontSize=14.sp,color=p.text)
        }
        HorizontalDivider(color=p.line)
        SectionHeader("Per-app ledger","Edit allowances",limits)
        rows.forEachIndexed { i, row -> LedgerRow(row,i) }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().border(1.dp,p.line,RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment=Alignment.CenterVertically) {
            Image(painterResource(vesperAsset(p.appearance,if(!tracking) VesperMood.PAUSED else VesperMood.CALM)),contentDescription=null,modifier=Modifier.size(55.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if(!tracking) "Vesper is resting." else if(ready) "Vesper is watching." else "Set up your guard.",fontFamily=GuardSans,fontWeight=FontWeight.Bold,color=p.text,fontSize=13.sp)
                Text(if(streak>0) "$streak days under your allowances" else "Make the next scroll a choice.",fontFamily=GuardSans,color=p.muted,fontSize=12.sp)
            }
            if(!ready || !tracking) TextButton(onClick=setup) { Text("Settings",fontSize=12.sp,color=p.accent) }
        }
    }
}

@Composable private fun BudgetDial(rows:List<AppLedger>,used:Int,limit:Int,left:Int) {
    val p = LocalGuardPalette.current
    val isTracery = p.appearance == GuardAppearance.TRACERY
    BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max=310.dp).padding(horizontal=4.dp),contentAlignment=Alignment.Center) {
        val diameter = minOf(maxWidth, 286.dp)
        Box(Modifier.size(diameter).semantics { contentDescription = "$used reels counted, $left remaining" },contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c=center; val r=size.minDimension/2
                fun pt(rad:Float,deg:Float):Offset { val a=deg*PI/180; return c+Offset((cos(a)*rad).toFloat(),(sin(a)*rad).toFloat()) }
                drawCircle(p.surface,r*.98f)
                drawCircle(p.line,r*.97f,style=Stroke(1.dp.toPx()))
                if(isTracery) {
                    // Original rose-window geometry: petal tracery, pointed arches, and glass panes.
                    val outer=r*.91f; val inner=r*.61f
                    for(i in 0 until 12) {
                        val angle=i*30f-90f
                        val path=Path().apply {
                            val a=pt(inner,angle-15);val b=pt(outer,angle);val d=pt(inner,angle+15)
                            moveTo(a.x,a.y)
                            quadraticBezierTo(pt(r*.83f,angle-18).x,pt(r*.83f,angle-18).y,b.x,b.y)
                            quadraticBezierTo(pt(r*.83f,angle+18).x,pt(r*.83f,angle+18).y,d.x,d.y)
                            quadraticBezierTo(pt(r*.48f,angle).x,pt(r*.48f,angle).y,a.x,a.y)
                            close()
                        }
                        drawPath(path,p.segments[i%p.segments.size].copy(alpha=.13f))
                        drawPath(path,p.line,style=Stroke(1.1.dp.toPx()))
                        val q=pt(r*.95f,angle); drawCircle(p.accent.copy(alpha=.7f),1.25.dp.toPx(),q)
                    }
                    drawCircle(p.accent.copy(alpha=.65f),r*.57f,style=Stroke(1.dp.toPx()))
                    drawCircle(p.background,r*.545f)
                } else {
                    for(i in 0 until 100) {
                        val a=i*3.6f-90
                        drawLine(if(i%10==0) p.muted else p.line,pt(r*(if(i%10==0) .87f else .91f),a),pt(r*.95f,a),
                            strokeWidth=if(i%10==0) 1.3.dp.toPx() else .7.dp.toPx())
                    }
                    drawCircle(p.line,r*.84f,style=Stroke(.7.dp.toPx()))
                }
                val rr=r*(if(isTracery) .73f else .77f)
                var start=-90f
                rows.forEachIndexed { i,row ->
                    if(row.budget.enabled && limit>0) {
                        val span=360f*row.budget.limit/limit
                        val gap=minOf(2.5f,span*.15f); val sweep=(span-gap).coerceAtLeast(0f)
                        val tl=Offset(c.x-rr,c.y-rr);val sz=Size(rr*2,rr*2)
                        val stroke=Stroke(width=if(isTracery) 7.dp.toPx() else 9.dp.toPx(),cap=StrokeCap.Butt)
                        drawArc(p.line,start,sweep,false,tl,sz,style=stroke)
                        drawArc(p.segments[i%p.segments.size],start,sweep*row.budget.fraction,false,tl,sz,style=stroke)
                        start+=span
                    }
                }
            }
            Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.widthIn(max=diameter*.64f)) {
                SmallCaps("DAILY ALLOWANCE",p.muted)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("$used",fontFamily=p.display,fontSize=(if(used>999) 51 else 70).sp,lineHeight=73.sp,color=p.text,maxLines=1)
                    Text(" / $limit",fontFamily=GuardMono,fontSize=12.sp,color=p.muted,maxLines=1)
                }
                SmallCaps("REELS COUNTED",p.muted)
                Text("$left remaining",fontFamily=GuardSans,fontSize=12.sp,color=p.accent,modifier=Modifier.padding(top=7.dp),textAlign=TextAlign.Center)
            }
        }
    }
}

@Composable private fun LedgerRow(row:AppLedger,index:Int) {
    val p=LocalGuardPalette.current; val b=row.budget
    HorizontalDivider(color=p.line)
    Row(Modifier.fillMaxWidth().padding(vertical=9.dp).heightIn(min=37.dp),verticalAlignment=Alignment.CenterVertically) {
        AppMark(row.info.appName)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(row.info.appName,color=p.text,fontFamily=GuardSans,fontWeight=FontWeight.Bold,fontSize=13.sp)
            Spacer(Modifier.height(7.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(p.line)) {
                Box(Modifier.fillMaxWidth(b.fraction).fillMaxHeight().background(
                    if(b.remaining==0) p.warning else if(b.remaining<=5) p.accent else p.segments[index%p.segments.size]))
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment=Alignment.End,modifier=Modifier.widthIn(min=63.dp)) {
            Text("${b.used} / ${b.limit}",fontFamily=GuardMono,fontSize=13.sp,color=if(b.enabled&&b.remaining<=5)p.warning else p.text)
            Text(if(b.enabled) "${b.remaining} LEFT" else "DISABLED",fontFamily=GuardMono,fontSize=10.sp,color=p.muted)
        }
    }
}
@Composable private fun AppMark(name:String) {
    val p=LocalGuardPalette.current
    Box(Modifier.size(35.dp).border(1.dp,p.line,RoundedCornerShape(9.dp)).background(p.surface,RoundedCornerShape(9.dp)),contentAlignment=Alignment.Center) {
        val icon=when(name){ "Instagram"->Icons.Outlined.CameraAlt; "YouTube"->Icons.Outlined.PlayCircleOutline
            "TikTok"->Icons.Outlined.MusicNote; "Facebook"->Icons.Outlined.Public; "Snapchat"->Icons.Outlined.ChatBubbleOutline
            else->Icons.Outlined.Apps }
        Icon(icon,contentDescription=null,tint=p.text,modifier=Modifier.size(19.dp))
    }
}

@Composable private fun HistoryPage(repo:ReelRepository, rows:List<AppLedger>) {
    val p=LocalGuardPalette.current
    val history by repo.allHistoricalCounts.collectAsStateWithLifecycle(initialValue =emptyList())
    val sessions by repo.allSessions.collectAsStateWithLifecycle(initialValue =emptyList())
    val overrides by repo.allOverrides.collectAsStateWithLifecycle(initialValue =emptyList())
    val streak by repo.streakFlow.collectAsStateWithLifecycle(initialValue =0)
    var days by rememberSaveable { mutableIntStateOf(7) }
    val fmt=remember { SimpleDateFormat(ReelRepository.DATE_FORMAT,Locale.getDefault()) }
    val daily=remember(history,days) {
        val byDate=history.groupBy { it.date }
        (days-1 downTo 0).map { offset -> Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR,-offset) }.time }
            .map { day -> byDate[fmt.format(day)]?.sumOf { it.reelCount } ?: 0 }
    }
    PageColumn {
        PageHeading("THE LONG VIEW","History.","Patterns, not punishment. Notice where your attention goes.")
        Row(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
            listOf(7,30).forEach { n -> FilterChip(selected=days==n,onClick={days=n},label={Text("$n days",fontFamily=GuardSans)}) }
        }
        val maxVal=maxOf(1,daily.maxOrNull()?:0)
        Row(Modifier.fillMaxWidth().height(185.dp).padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(if(days==7) 8.dp else 2.dp),verticalAlignment=Alignment.Bottom) {
            daily.forEachIndexed { i,value ->
                Column(Modifier.weight(1f).fillMaxHeight(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Bottom) {
                    if(days==7)Text("$value",fontFamily=GuardMono,fontSize=10.sp,color=p.muted)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.widthIn(max=28.dp).fillMaxWidth(.86f).height(maxOf(2.dp,132.dp*(value.toFloat()/maxVal)))
                        .background(if(i==daily.lastIndex)p.accent else p.segments[1],RoundedCornerShape(topStart=2.dp,topEnd=2.dp))
                        .semantics { contentDescription = "$value reels, day ${i+1}" })
                    if(days==7)Text(SimpleDateFormat("EEE",Locale.getDefault()).format(Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,i-6)}.time).take(2),fontSize=10.sp,color=p.muted)
                }
            }
        }
        HorizontalDivider(color=p.line)
        Row(Modifier.fillMaxWidth().padding(vertical=17.dp)) {
            listOf("DAILY AVG." to (daily.sum()/days), "DAYS UNDER LIMIT" to streak).forEach { (label,n) ->
                Column(Modifier.weight(1f)) { SmallCaps(label);Text("$n",fontFamily=p.display,fontSize=39.sp,color=p.text) }
            }
        }
        HorizontalDivider(color=p.line)
        SectionHeader("Today’s breakdown")
        rows.forEachIndexed{i,r->LedgerRow(r,i)}
        SectionHeader("Recent sessions")
        if(sessions.isEmpty())Text("No recorded sessions yet.",color=p.muted,fontSize=13.sp)
        else sessions.take(8).forEach { item ->
            HorizontalDivider(color=p.line); Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                Text(SimpleDateFormat("dd MMM · HH:mm",Locale.getDefault()).format(Date(item.sessionStartTime)),color=p.muted,fontSize=12.sp)
                Text("${item.totalReels} reels",fontFamily=GuardMono,color=p.text,fontSize=12.sp)
            }
        }
        SectionHeader("Emergency overrides")
        if(overrides.isEmpty()) Text("No emergency overrides recorded.",color=p.muted,fontSize=13.sp)
        else overrides.take(8).forEach { o ->
            HorizontalDivider(color=p.line)
            Text("${repo.targetApps.find { it.packageName==o.appName }?.appName ?: o.appName} · ${SimpleDateFormat("dd MMM HH:mm",Locale.getDefault()).format(Date(o.timestamp))}",
                color=p.text,fontSize=12.sp,modifier=Modifier.padding(top=8.dp))
            Text(o.reason,color=p.muted,fontSize=11.sp,modifier=Modifier.padding(bottom=8.dp))
        }
    }
}

@Composable private fun LimitsPage(repo:ReelRepository,rows:List<AppLedger>) {
    val p=LocalGuardPalette.current
    val limits=remember { mutableStateMapOf<String,String>().apply { rows.forEach { put(it.info.packageName,it.budget.limit.toString()) } } }
    val enabled=remember { mutableStateMapOf<String,Boolean>().apply { rows.forEach { put(it.info.packageName,it.budget.enabled) } } }
    var message by remember { mutableStateOf("") }
    PageColumn {
        PageHeading("INTENTIONAL LIMITS","Allowances.","Choose a daily allowance for each app. Changes are saved together.")
        rows.forEach { row ->
            val pkg=row.info.packageName
            HorizontalDivider(color=p.line)
            Row(Modifier.fillMaxWidth().padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                AppMark(row.info.appName);Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(row.info.appName,fontWeight=FontWeight.Bold,fontFamily=GuardSans,color=p.text,fontSize=13.sp)
                    Text("${row.budget.used} counted today",fontFamily=GuardSans,color=p.muted,fontSize=11.sp)
                }
                OutlinedTextField(value=limits[pkg]?:row.budget.limit.toString(),onValueChange={ text -> if(text.length<=4&&text.all{it.isDigit()}) limits[pkg]=text },
                    modifier=Modifier.width(76.dp).semantics{contentDescription="${row.info.appName} allowance"},
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),singleLine=true,
                    textStyle=androidx.compose.ui.text.TextStyle(fontFamily=GuardMono,fontSize=14.sp,textAlign=TextAlign.Center))
                Spacer(Modifier.width(8.dp))
                Switch(checked=enabled[pkg]?:row.budget.enabled,onCheckedChange={enabled[pkg]=it},
                    modifier=Modifier.semantics{contentDescription="${row.info.appName} tracking"})
            }
        }
        HorizontalDivider(color=p.line)
        Row(Modifier.fillMaxWidth().padding(top=22.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            OutlinedButton(onClick={
                rows.forEach { limits[it.info.packageName]=it.budget.limit.toString();enabled[it.info.packageName]=it.budget.enabled };message="Changes discarded."
            },modifier=Modifier.weight(1f).heightIn(min=46.dp),shape=RoundedCornerShape(9.dp)){Text("Discard")}
            Button(onClick={
                if(rows.any{ (limits[it.info.packageName]?.toIntOrNull() ?: 0) !in 1..9999 }) message="Enter a whole number from 1 to 9999."
                else { rows.forEach { row -> val pkg=row.info.packageName; repo.setAppLimit(pkg,limits[pkg]!!.toInt());repo.setAppEnabled(pkg,enabled[pkg]?:true) };message="Allowances saved." }
            },modifier=Modifier.weight(1f).heightIn(min=46.dp),shape=RoundedCornerShape(9.dp)){Text("Save")}
        }
        if(message.isNotEmpty())Text(message,color=p.accent,fontSize=12.sp,modifier=Modifier.padding(top=10.dp))
        Text("Lowering an allowance does not erase already recorded counts.",fontFamily=GuardSans,color=p.muted,fontSize=12.sp,modifier=Modifier.padding(top=14.dp))
    }
}

@Composable private fun ToggleLine(title:String,subtitle:String,checked:Boolean,onChange:(Boolean)->Unit) {
    val p=LocalGuardPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=10.dp)) {
            Text(title,fontFamily=GuardSans,fontWeight=FontWeight.Bold,color=p.text,fontSize=14.sp)
            Text(subtitle,fontFamily=GuardSans,color=p.muted,fontSize=12.sp,lineHeight=17.sp)
        }
        Switch(checked,onChange,modifier=Modifier.semantics{contentDescription=title})
    }
    HorizontalDivider(color=p.line)
}
@Composable private fun PermissionLines() {
    val p=LocalGuardPalette.current;val context=LocalContext.current
    var states by remember { mutableStateOf(listOf(false,false)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner,context) {
        val observer=LifecycleEventObserver { _, event ->
            if(event == Lifecycle.Event.ON_RESUME) states=listOf(Permissions.isAccessibilityEnabled(context,ReelTrackerAccessibilityService::class.java),Permissions.canDrawOverlays(context))
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val titles=listOf("Accessibility service","Display over other apps")
    val details=listOf("Event-driven detection on supported apps.","Display Vesper and the cooldown screen.")
    val actions=listOf<()->Unit>({Permissions.openAccessibilitySettings(context)},{Permissions.openOverlaySettings(context)})
    titles.forEachIndexed { i,title ->
        Row(Modifier.fillMaxWidth().clickable(onClick=actions[i]).padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)){Text(title,color=p.text,fontWeight=FontWeight.Bold,fontFamily=GuardSans,fontSize=13.sp);Text(details[i],color=p.muted,fontSize=11.sp)}
            Text(if(states[i])"READY" else "OPEN ↗",fontFamily=GuardMono,color=if(states[i])p.success else p.accent,fontSize=11.sp)
        };HorizontalDivider(color=p.line)
    }
}
@Composable private fun SettingsPage(repo:ReelRepository) {
    val p=LocalGuardPalette.current;val tracking by repo.isServiceEnabled.collectAsStateWithLifecycle()
    val mascot by repo.mascotEnabled.collectAsStateWithLifecycle();val biometric by repo.biometricOverrideEnabled.collectAsStateWithLifecycle()
    val cooldown by repo.cooldownDurationMinutes.collectAsStateWithLifecycle()
    val context=LocalContext.current;val scope=rememberCoroutineScope();var reset by remember{mutableStateOf(false)}
    PageColumn {
        PageHeading("THE GUARD SERVES YOU","Settings.")
        SectionHeader("Appearance")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            GuardAppearance.entries.forEach { style ->
                val q=guardPalette(style); val chosen=p.appearance==style
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(q.background)
                    .border(if(chosen)2.dp else 1.dp,if(chosen)p.accent else p.line,RoundedCornerShape(12.dp))
                    .selectable(selected=chosen,onClick={repo.setAppearance(style)}).padding(12.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Image(painterResource(vesperAsset(style,VesperMood.CALM)),null,Modifier.size(67.dp))
                    Text(if(style==GuardAppearance.TRACERY)"Tracery" else "Nocturne",fontFamily=q.display,color=q.text,fontSize=25.sp)
                    Text(if(chosen)"SELECTED" else "SELECT",fontFamily=GuardMono,color=q.muted,fontSize=10.sp)
                }
            }
        }
        SectionHeader("Tracking")
        ToggleLine("Guard engine","Pause counting and overlays.",tracking,repo::setServiceEnabled)
        ToggleLine("Vesper mascot","Use the character beside the live counter.",mascot,repo::setMascotEnabled)
        ToggleLine("Biometric override","Confirm identity before breaking cooldown.",biometric,repo::setBiometricOverrideEnabled)
        SectionHeader("Cooldown duration")
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf(5,10,15,30).forEach { m -> FilterChip(selected=cooldown==m,onClick={repo.setCooldownDuration(m)},label={Text("${m}m",fontSize=11.sp)},modifier=Modifier.weight(1f)) }
        }
        SectionHeader("Android permissions")
        PermissionLines()
        SectionHeader("Your data")
        OutlinedButton(onClick={scope.launch{
            try{
                val file=repo.generateCSVExport();val uri=FileProvider.getUriForFile(context,"${context.packageName}.fileprovider",file)
                val intent=Intent(Intent.ACTION_SEND).apply{type="text/csv";putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
                context.startActivity(Intent.createChooser(intent,"Share ReelGuard export"))
            }catch(e:Exception){Toast.makeText(context,"Export unavailable: ${e.localizedMessage}",Toast.LENGTH_LONG).show()}
        }},modifier=Modifier.fillMaxWidth()){Text("Export CSV")}
        TextButton(onClick={reset=true},modifier=Modifier.fillMaxWidth()){Text("Reset all recorded data",color=p.warning)}
        Text("ReelGuard tracks scroll gestures locally. A gesture is an estimate of a reel, not recognition of video contents.",fontFamily=GuardSans,color=p.muted,fontSize=12.sp,lineHeight=18.sp)
    }
    if(reset)AlertDialog(onDismissRequest={reset=false},title={Text("Wipe all recorded data?")},
        text={Text("Daily counters, session logs, overrides and streaks will be permanently deleted.")},
        confirmButton={TextButton(onClick={reset=false;scope.launch{repo.clearAllData()}}){Text("Wipe",color=p.warning)}},
        dismissButton={TextButton(onClick={reset=false}){Text("Cancel")}})
}

@Composable fun GuardOnboarding(repo:ReelRepository,onFinished:()->Unit) {
    val p=LocalGuardPalette.current;var page by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(p.background).systemBarsPadding().padding(horizontal=24.dp)) {
        SmallCaps("REELGUARD  /  ${page+1} OF 2",p.accent)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top=24.dp),
            horizontalAlignment=Alignment.CenterHorizontally) {
            if(page==0) {
                Image(painterResource(vesperAsset(p.appearance,VesperMood.CALM)),null,Modifier.size(180.dp))
                Text("A little less\nnoise.",fontFamily=p.display,color=p.text,fontSize=54.sp,textAlign=TextAlign.Center,lineHeight=54.sp)
                Text("Set a reel allowance. Vesper keeps count while you use supported apps. All tracking stays on this device.",
                    color=p.muted,fontSize=14.sp,textAlign=TextAlign.Center,lineHeight=22.sp,modifier=Modifier.padding(vertical=18.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    GuardAppearance.entries.forEach{style->FilterChip(selected=p.appearance==style,onClick={repo.setAppearance(style)},label={Text(if(style==GuardAppearance.TRACERY)"Tracery" else "Nocturne")})}
                }
            } else {
                PageHeading("CHOOSE YOUR ACCESS","Set up guard.","Accessibility detects scroll gestures. Overlay access shows the visible counter and cooldown. You can revoke either in Android settings.")
                PermissionLines()
            }
        }
        Button(onClick={if(page==0) page=1 else onFinished()},modifier=Modifier.fillMaxWidth().padding(vertical=12.dp).heightIn(min=50.dp),shape=RoundedCornerShape(10.dp)){
            Text(if(page==0)"Continue" else "Open ReelGuard")
        }
        if(page==1)TextButton(onClick={page=0},modifier=Modifier.fillMaxWidth()){Text("Back")}
    }
}
