package com.prachurjo.liquidos

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.HideSource
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val defaultHomeLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    private val wallpaperPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { try { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}; getSharedPreferences("liquidos", MODE_PRIVATE).edit().putString("wallpaper", it.toString()).apply() } }
    private val backupExporter = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let { writeBackup(it) } }
    private val backupImporter = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let { readBackup(it) } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { LiquidLauncher(onDefaultHome = ::requestDefaultHome, onPickWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) }, onExportBackup = { backupExporter.launch("LiquidOS-backup.json") }, onImportBackup = { backupImporter.launch(arrayOf("application/json", "text/*")) }) }
    }
    private fun writeBackup(uri: Uri) {
        val prefs = getSharedPreferences("liquidos", MODE_PRIVATE)
        val json = JSONObject()
        prefs.all.forEach { (key, value) ->
            when(value) { is String -> json.put(key, value); is Int -> json.put(key,value); is Boolean -> json.put(key,value); is Long -> json.put(key,value); is Set<*> -> json.put(key, JSONArray(value.toList())) }
        }
        contentResolver.openOutputStream(uri)?.use { it.write(json.toString(2).toByteArray()) }
    }
    private fun readBackup(uri: Uri) {
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { JSONObject(it.readText()) } ?: return
            val editor = getSharedPreferences("liquidos", MODE_PRIVATE).edit().clear()
            json.keys().forEach { key ->
                val value = json.get(key)
                when(value) { is String -> editor.putString(key,value); is Boolean -> editor.putBoolean(key,value); is Int -> editor.putInt(key,value); is Long -> editor.putLong(key,value); is JSONArray -> editor.putStringSet(key,(0 until value.length()).map { value.getString(it) }.toSet()) }
            }
            editor.apply()
            recreate()
        } catch (_: Exception) { }
    }
    private fun requestDefaultHome() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) defaultHomeLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
    }
}

private data class AppEntry(val name:String, val pkg:String, val icon:Drawable)
private data class PlacedApp(val pkg:String, val page:Int)
private data class FolderEntry(val id:String, val name:String, val packages:List<String>, val page:Int)
private enum class Screen { HOME, DRAWER, SETTINGS, HIDDEN }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun LiquidLauncher(onDefaultHome:()->Unit, onPickWallpaper:()->Unit, onExportBackup:()->Unit, onImportBackup:()->Unit) {
    val ctx= LocalContext.current
    val prefs=remember { ctx.getSharedPreferences("liquidos",Context.MODE_PRIVATE) }
    var apps by remember { mutableStateOf(discoverApps(ctx)) }
    var screen by remember { mutableStateOf(Screen.HOME) }
    var query by remember { mutableStateOf("") }
    var edit by remember { mutableStateOf(false) }
    var pages by remember { mutableIntStateOf(prefs.getInt("pages",2).coerceIn(1,8)) }
    var placed by remember { mutableStateOf(readPlaced(prefs)) }
    var folders by remember { mutableStateOf(readFolders(prefs)) }
    var hidden by remember { mutableStateOf(readStringSet(prefs,"hidden").toSet()) }
    var dock by remember { mutableStateOf(readStringList(prefs,"dock").ifEmpty { apps.take(4).map{it.pkg} }) }
    var columns by remember { mutableIntStateOf(prefs.getInt("columns",4).coerceIn(3,6)) }
    var iconSize by remember { mutableIntStateOf(prefs.getInt("iconSize",58).coerceIn(42,76)) }
    var dark by remember { mutableStateOf(prefs.getBoolean("dark",true)) }
    var accentIndex by remember { mutableIntStateOf(prefs.getInt("accent",0).coerceIn(0,5)) }
    var animMode by remember { mutableStateOf(prefs.getString("motion","Balanced") ?: "Balanced") }
    var wallpaperUri by remember { mutableStateOf(prefs.getString("wallpaper",null)) }
    var folderTarget by remember { mutableStateOf<String?>(null) }
    var folderName by remember { mutableStateOf("") }
    var folderDialog by remember { mutableStateOf(false) }
    var contextApp by remember { mutableStateOf<AppEntry?>(null) }
    var contextFolder by remember { mutableStateOf<FolderEntry?>(null) }
    var toast by remember { mutableStateOf("") }
    var dragged by remember { mutableStateOf<String?>(null) }
    var dragTarget by remember { mutableIntStateOf(-1) }
    val pager= rememberPagerState(pageCount={pages})
    val scope= rememberCoroutineScope()
    val accent=listOf(Color(0xFF67B7FF),Color(0xFF55E5D1),Color(0xFFB48AFF),Color(0xFFFF83C6),Color(0xFF8BE59A),Color(0xFFFFB86B))[accentIndex]
    val visibleApps=apps.filter { it.pkg !in hidden }
    val filtered=visibleApps.filter { it.name.contains(query,true) }.sortedBy { it.name.lowercase() }
    fun saveAll(){
        prefs.edit().putInt("pages",pages).putInt("columns",columns).putInt("iconSize",iconSize).putBoolean("dark",dark).putInt("accent",accentIndex).putString("motion",animMode).putString("wallpaper",wallpaperUri).putString("placed",JSONArray().apply{placed.forEach{put(JSONObject().put("pkg",it.pkg).put("page",it.page))}}.toString()).putString("folders",JSONArray().apply{folders.forEach{put(JSONObject().put("id",it.id).put("name",it.name).put("page",it.page).put("packages",JSONArray(it.packages)))}}.toString()).putStringSet("hidden",hidden).putString("dock",JSONArray(dock).toString()).apply()
    }
    val base=if(dark) Color(0xFF080A10) else Color(0xFFF0F3F8)
    val fg=if(dark) Color.White else Color(0xFF18202B)
    MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=accent,background=base,surface=Color(0xFF171C27)) else lightColorScheme(primary=accent,background=base,surface=Color.White)) {
        Box(Modifier.fillMaxSize().background(base)) {
            wallpaperUri?.let { uriString ->
                val wallpaperBitmap = remember(uriString) { try { ctx.contentResolver.openInputStream(Uri.parse(uriString))?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } } catch (_: Exception) { null } }
                if (wallpaperBitmap != null) {
                    Image(wallpaperBitmap, contentDescription="Selected wallpaper", modifier=Modifier.fillMaxSize(), contentScale=ContentScale.Crop)
                    Box(Modifier.fillMaxSize().background(if(dark) Color.Black.copy(.32f) else Color.White.copy(.18f)))
                } else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(accent.copy(.22f),base,accent.copy(.10f)))))
            } ?: run {
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(accent.copy(.25f),Color.Transparent),radius=950f,center=androidx.compose.ui.geometry.Offset(900f,200f))))
                Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(Color(0xFF9C76FF).copy(.13f),Color.Transparent),radius=850f,center=androidx.compose.ui.geometry.Offset(100f,1500f))))
            }
            Column(Modifier.fillMaxSize().padding(horizontal=18.dp).pointerInput(screen, edit) { if (screen == Screen.HOME && !edit) { var total = 0f; detectVerticalDragGestures(onVerticalDrag = { change, delta -> total += delta; change.consume() }, onDragEnd = { if (total < -70f) { screen = Screen.DRAWER; query = "" } else if (total > 70f) { screen = Screen.DRAWER; query = "" }; total = 0f }, onDragCancel = { total = 0f }) } }) {
                Spacer(Modifier.height(36.dp))
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                    Column {
                        Text(SimpleDateFormat("EEEE • MMMM d",Locale.getDefault()).format(Date()).uppercase(),fontSize=11.sp,letterSpacing=1.5.sp,color=fg.copy(.65f),fontWeight=FontWeight.Medium)
                        Text(SimpleDateFormat("HH:mm",Locale.getDefault()).format(Date()),fontSize=54.sp,fontWeight=FontWeight.Light,color=fg,letterSpacing=(-2).sp)
                    }
                    Surface(color=fg.copy(.08f),shape=RoundedCornerShape(18.dp),border= androidx.compose.foundation.BorderStroke(1.dp,fg.copy(.12f))) {
                        IconButton(onClick={screen=Screen.SETTINGS}) { Icon(Icons.Rounded.Tune,"Settings",tint=fg) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                AnimatedContent(screen, modifier=Modifier.weight(1f), transitionSpec={ (fadeIn()+scaleIn(.98f)) togetherWith (fadeOut()+scaleOut(.98f)) },label="screen") { current ->
                    when(current){
                        Screen.HOME -> {
                            HorizontalPager(state=pager,modifier=Modifier.fillMaxSize(),userScrollEnabled=!edit) { page ->
                                val pageApps=visibleApps.filter { placed.find{p->p.pkg==it.pkg}?.page ?: defaultPage(it,apps)==page }.sortedBy{it.name.lowercase()}
                                LazyVerticalGrid(GridCells.Fixed(columns),modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(top=14.dp,bottom=20.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
                                    itemsIndexed(pageApps,key={_,a->a.pkg}) { index,app ->
                                        AppTile(app,fg,iconSize,edit,accent,onTap={launch(ctx,app)},onLong={contextApp=app},onDragStart={dragged=app.pkg;dragTarget=index},onDragOver={dragTarget=it},onDragEnd={
                                            val moving=dragged
                                            if(moving!=null){
                                                val over=pageApps.getOrNull(dragTarget)
                                                if(over!=null&&over.pkg!=moving){
                                                    // Drop one app on another creates a folder.
                                                    val existing=folders.find{moving in it.packages||over.pkg in it.packages}
                                                    folders=if(existing!=null) folders.map{if(it.id==existing.id)it.copy(packages=(it.packages+moving+over.pkg).distinct())else it} else folders+FolderEntry("folder_${System.currentTimeMillis()}","Folder",listOf(over.pkg,moving),page)
                                                    placed=placed.filterNot{it.pkg==moving||it.pkg==over.pkg}; toast="Folder created"
                                                }else placed=placed.filterNot{it.pkg==moving}+PlacedApp(moving,page)
                                                saveAll()
                                            };dragged=null;dragTarget=-1
                                        })
                                    }
                                    items(folders.filter{it.page==page},key={it.id}){folder-> FolderTile(folder,apps,fg,accent,onOpen={contextFolder=folder},onLong={contextFolder=folder}) }
                                }
                            }
                            Row(Modifier.align(Alignment.CenterHorizontally).padding(vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                repeat(pages) { p ->
                                    Box(Modifier.size(if (pager.currentPage == p) 8.dp else 6.dp).background(fg.copy(if (pager.currentPage == p) .85f else .3f), CircleShape))
                                }
                            }
                        }
                        Screen.DRAWER -> {
                            Column(Modifier.fillMaxSize()) {
                                GlassSearch(query,{query=it},fg,accent,"Search apps")
                                LazyVerticalGrid(GridCells.Fixed(columns),Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){items(filtered,key={it.pkg}){app->AppTile(app,fg,iconSize,false,accent,{launch(ctx,app)},{contextApp=app})}}
                            }
                        }
                        Screen.HIDDEN -> {
                            Column(Modifier.fillMaxSize()) {
                                Text("Hidden apps",color=fg,fontSize=22.sp,fontWeight=FontWeight.SemiBold)
                                LazyVerticalGrid(GridCells.Fixed(columns),Modifier.fillMaxSize(),contentPadding=PaddingValues(vertical=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){items(apps.filter{it.pkg in hidden},key={it.pkg}){app->AppTile(app,fg,iconSize,false,accent,{},{contextApp=app})}}
                            }
                        }
                        Screen.SETTINGS -> SettingsPage(fg,accent,dark,columns,iconSize,animMode,hidden.size,onBack={screen=Screen.HOME},onDark={dark=it;saveAll()},onColumns={columns=it;saveAll()},onIconSize={iconSize=it;saveAll()},onAccent={accentIndex=it;saveAll()},onMotion={animMode=it;saveAll()},onWallpaper=onPickWallpaper,onHideApps={screen=Screen.HIDDEN},onBackup=onExportBackup,onRestore=onImportBackup,onDefault=onDefaultHome,onRefresh={apps=discoverApps(ctx);toast="Apps refreshed"},onReset={prefs.edit().clear().apply();placed=emptyList();folders=emptyList();hidden=emptySet();dock=apps.take(4).map{it.pkg};pages=2;columns=4;iconSize=58;dark=true;accentIndex=0;saveAll();toast="Launcher settings reset"})
                    }
                }
                if(screen==Screen.HOME){
                    GlassDock(fg,accent) {
                        dock.take(5).forEach { pkg->apps.find{it.pkg==pkg}?.let{app->DockApp(app,iconSize.coerceAtMost(50),{launch(ctx,app)},{contextApp=app})} }
                        DockAction(Icons.Rounded.Search,"Search",{screen=Screen.DRAWER;query=""})
                        DockAction(Icons.Rounded.Apps,"Drawer",{screen=Screen.DRAWER;query=""})
                    }
                    Spacer(Modifier.height(12.dp))
                    if(edit) Surface(color=fg.copy(.08f),shape=RoundedCornerShape(20.dp),border= androidx.compose.foundation.BorderStroke(1.dp,fg.copy(.12f))) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceEvenly){
                            Text("Edit Home",color=fg,modifier=Modifier.weight(1f).padding(start=8.dp))
                            IconButton(onClick={
                                if (pages > 1) {
                                    pages--
                                    placed = placed.map { if (it.page >= pages) it.copy(page = pages - 1) else it }
                                    folders = folders.map { if (it.page >= pages) it.copy(page = pages - 1) else it }
                                    saveAll()
                                    scope.launch { pager.animateScrollToPage(pager.currentPage.coerceAtMost(pages - 1)) }
                                }
                            }) { Icon(Icons.Rounded.Delete,"Remove page",tint=fg) }
                            IconButton(onClick={pages=(pages+1).coerceAtMost(8);saveAll();scope.launch{pager.animateScrollToPage(pages-1)}}){Icon(Icons.Rounded.Add,"Add page",tint=fg)}
                            IconButton(onClick={edit=false;saveAll()}){Icon(Icons.Rounded.Check,"Done",tint=accent)}
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if(contextApp!=null){
                val app=contextApp!!
                AlertDialog(onDismissRequest={contextApp=null},containerColor=if(dark)Color(0xFF202635)else Color.White,title={Text(app.name,color=fg)},text={Column {
                    MenuRow("Open",Icons.Rounded.Home){launch(ctx,app);contextApp=null}
                    MenuRow("App info",Icons.Rounded.Info){ctx.startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:${app.pkg}")));contextApp=null}
                    MenuRow(if(app.pkg in hidden)"Unhide app" else "Hide from drawer",Icons.Rounded.HideSource){hidden=if(app.pkg in hidden)hidden-app.pkg else hidden+app.pkg;saveAll();contextApp=null}
                    MenuRow("Add to Dock",Icons.Rounded.Star){dock=(dock.filterNot{it==app.pkg}+app.pkg).take(5);saveAll();contextApp=null}
                    MenuRow("Remove from Home",Icons.Rounded.Delete){placed=placed.filterNot{it.pkg==app.pkg};saveAll();contextApp=null}
                }},confirmButton={TextButton(onClick={contextApp=null}){Text("Close")}})
            }
            if(contextFolder!=null){val f=contextFolder!!;AlertDialog(onDismissRequest={contextFolder=null},containerColor=if(dark)Color(0xFF202635)else Color.White,title={Text(f.name,color=fg)},text={Column{f.packages.mapNotNull{pkg->apps.find{it.pkg==pkg}}.forEach{AppTile(it,fg,48,false,accent,{launch(ctx,it)},{})};TextButton(onClick={folderName=f.name;folderTarget=f.id;folderDialog=true}){Text("Rename folder")};TextButton(onClick={folders=folders.filterNot{it.id==f.id};saveAll();contextFolder=null}){Text("Delete folder")}}},confirmButton={TextButton(onClick={contextFolder=null}){Text("Done")}})}
            if(folderDialog)AlertDialog(onDismissRequest={folderDialog=false},title={Text("Rename folder")},text={OutlinedTextField(folderName,{folderName=it},singleLine=true)},confirmButton={TextButton(onClick={folders=folders.map{if(it.id==folderTarget)it.copy(name=folderName.ifBlank{"Folder"})else it};saveAll();folderDialog=false;contextFolder=null}){Text("Save")}},dismissButton={TextButton(onClick={folderDialog=false}){Text("Cancel")}})
            if(toast.isNotBlank())SnackbarHost(remember{SnackbarHostState()},Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable private fun AppTile(app:AppEntry,fg:Color,size:Int,edit:Boolean,accent:Color,onTap:()->Unit,onLong:()->Unit,onDragStart:(()->Unit)?=null,onDragOver:((Int)->Unit)?=null,onDragEnd:(()->Unit)?=null){
    var pressed by remember{mutableStateOf(false)};val scale by animateFloatAsState(if(pressed).93f else 1f,animationSpec=spring(stiffness=650f),label="press")
    val bmp=remember(app.pkg){drawableBitmap(app.icon)}
    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.scale(scale).pointerInput(edit){if(edit&&onDragStart!=null){detectDragGestures(onDragStart={onDragStart()},onDrag={change,_ ->change.consume();onDragOver?.invoke(0)},onDragEnd={onDragEnd?.invoke()},onDragCancel={onDragEnd?.invoke()})}else detectTapGestures(onPress={pressed=true;tryAwaitRelease();pressed=false},onTap={onTap()},onLongPress={onLong()})}.padding(2.dp)){
        Image(bmp.asImageBitmap(),app.name,Modifier.size(size.dp).clip(RoundedCornerShape((size*.24).dp)))
        Spacer(Modifier.height(5.dp));Text(app.name,color=fg,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
@Composable private fun FolderTile(folder:FolderEntry,apps:List<AppEntry>,fg:Color,accent:Color,onOpen:()->Unit,onLong:()->Unit){
    val preview=folder.packages.take(4).mapNotNull{pkg->apps.find{it.pkg==pkg}}
    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable(onClick=onOpen).pointerInput(Unit){detectTapGestures(onLongPress={onLong()})}){
        Box(Modifier.size(58.dp).background(fg.copy(.10f),RoundedCornerShape(17.dp)).border(1.dp,fg.copy(.16f),RoundedCornerShape(17.dp)).padding(6.dp)){
            Column(verticalArrangement=Arrangement.spacedBy(3.dp)){preview.chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){row.forEach{Image(drawableBitmap(it.icon).asImageBitmap(),it.name,Modifier.size(20.dp))}}}}
        };Spacer(Modifier.height(5.dp));Text(folder.name,color=fg,fontSize=11.sp,maxLines=1)
    }
}
@Composable private fun DockApp(app:AppEntry,size:Int,onClick:()->Unit,onLong:()->Unit){Image(drawableBitmap(app.icon).asImageBitmap(),app.name,Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick=onClick).pointerInput(Unit){detectTapGestures(onLongPress={onLong()})})}
@Composable private fun DockAction(icon:androidx.compose.ui.graphics.vector.ImageVector,label:String,onClick:()->Unit) {
    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable(onClick=onClick).padding(horizontal=3.dp)) {
        Box(Modifier.size(40.dp).background(Color.White.copy(.13f),RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) {
            Icon(icon,label,tint=Color.White,modifier=Modifier.size(22.dp))
        }
    }
}
@Composable private fun GlassDock(fg:Color,accent:Color,content:@Composable RowScope.()->Unit){Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(fg.copy(.12f),accent.copy(.12f),fg.copy(.10f))),RoundedCornerShape(32.dp)).border(1.dp,fg.copy(.15f),RoundedCornerShape(32.dp)).padding(9.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically,content=content)}
@Composable private fun GlassSearch(query:String,onChange:(String)->Unit,fg:Color,accent:Color,placeholder:String){OutlinedTextField(query,onChange,Modifier.fillMaxWidth(),placeholder={Text(placeholder,color=fg.copy(.5f))},leadingIcon={Icon(Icons.Rounded.Search,null,tint=accent)},trailingIcon={if(query.isNotEmpty())IconButton(onClick={onChange("")}){Icon(Icons.Rounded.Close,null,tint=fg)}},singleLine=true,shape=RoundedCornerShape(24.dp),colors=OutlinedTextFieldDefaults.colors(focusedTextColor=fg,unfocusedTextColor=fg,cursorColor=accent,focusedContainerColor=fg.copy(.08f),unfocusedContainerColor=fg.copy(.06f),focusedBorderColor=accent.copy(.5f),unfocusedBorderColor=fg.copy(.12f)))}
@Composable private fun SettingsPage(
    fg: Color, accent: Color, dark: Boolean, columns: Int, iconSize: Int, motion: String, hiddenCount: Int,
    onBack: () -> Unit, onDark: (Boolean) -> Unit, onColumns: (Int) -> Unit, onIconSize: (Int) -> Unit,
    onAccent: (Int) -> Unit, onMotion: (String) -> Unit, onWallpaper: () -> Unit, onHideApps: () -> Unit,
    onBackup: () -> Unit, onRestore: () -> Unit, onDefault: () -> Unit, onRefresh: () -> Unit, onReset: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, null, tint = fg) }
            Text("Settings", color = fg, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.foundation.lazy.LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                SettingsCard("Appearance", Icons.Rounded.ColorLens, fg, accent) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Dark theme", color = fg, modifier = Modifier.weight(1f))
                        Switch(dark, onDark)
                    }
                    Text("Accent color", color = fg.copy(.7f))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val colors = listOf(Color(0xFF67B7FF), Color(0xFF55E5D1), Color(0xFFB48AFF), Color(0xFFFF83C6), Color(0xFF8BE59A), Color(0xFFFFB86B))
                        colors.forEachIndexed { index, color ->
                            Box(Modifier.size(30.dp).background(color, CircleShape).border(if (color == accent) 2.dp else 0.dp, fg, CircleShape).clickable { onAccent(index) })
                        }
                    }
                }
            }
            item {
                SettingsCard("Home layout", Icons.Rounded.GridView, fg, accent) {
                    Text("Columns: $columns", color = fg)
                    Slider(columns.toFloat(), { onColumns(it.toInt().coerceIn(3, 6)) }, valueRange = 3f..6f, steps = 2)
                    Text("Icon size: $iconSize dp", color = fg)
                    Slider(iconSize.toFloat(), { onIconSize(it.toInt()) }, valueRange = 42f..76f)
                }
            }
            item {
                SettingsCard("Motion", Icons.Rounded.Animation, fg, accent) {
                    Column {
                        listOf("Ultra Smooth", "Balanced", "Fast", "Reduced Motion", "Off").forEach { mode ->
                            Row(Modifier.fillMaxWidth().clickable { onMotion(mode) }, verticalAlignment = Alignment.CenterVertically) {
                                Text(mode, color = fg, modifier = Modifier.weight(1f))
                                RadioButton(motion == mode, { onMotion(mode) }, colors = RadioButtonDefaults.colors(selectedColor = accent))
                            }
                        }
                    }
                }
            }
            item { SettingsCard("Personalization", Icons.Rounded.Wallpaper, fg, accent) { ActionButton("Choose wallpaper", onWallpaper); ActionButton("Hidden apps ($hiddenCount)", onHideApps) } }
            item { SettingsCard("Launcher", Icons.Rounded.Home, fg, accent) { ActionButton("Set as default launcher", onDefault); ActionButton("Refresh installed apps", onRefresh) } }
            item { SettingsCard("Backup & restore", Icons.Rounded.Backup, fg, accent) { ActionButton("Export settings backup", onBackup); ActionButton("Import / restore backup", onRestore); Text("Backup stores launcher preferences and layout locally in JSON.", color = fg.copy(.55f), fontSize = 12.sp) } }
            item { SettingsCard("Reset", Icons.Rounded.Delete, fg, accent) { ActionButton("Reset launcher preferences", onReset) } }
            item { SettingsCard("About LiquidOS", Icons.Rounded.Info, fg, accent) { Text("LiquidOS Launcher • Version 1.0.0\nNative Android launcher concept by Prachurjo Sorkar Porosh", color = fg.copy(.7f), fontSize = 13.sp) } }
        }
    }
}
@Composable private fun SettingsCard(title:String,icon:androidx.compose.ui.graphics.vector.ImageVector,fg:Color,accent:Color,content:@Composable ColumnScope.()->Unit){Column(Modifier.fillMaxWidth().background(fg.copy(.06f),RoundedCornerShape(22.dp)).border(1.dp,fg.copy(.10f),RoundedCornerShape(22.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Row(verticalAlignment=Alignment.CenterVertically){Icon(icon,null,tint=accent);Spacer(Modifier.width(8.dp));Text(title,color=fg,fontWeight=FontWeight.SemiBold)};content()}}
@Composable private fun ActionButton(text:String,onClick:()->Unit){TextButton(onClick=onClick,modifier=Modifier.fillMaxWidth()){Text(text,modifier=Modifier.fillMaxWidth(),textAlign=androidx.compose.ui.text.style.TextAlign.Start)}}
@Composable private fun MenuRow(text:String,icon:androidx.compose.ui.graphics.vector.ImageVector,onClick:()->Unit){Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){Icon(icon,null);Spacer(Modifier.width(12.dp));Text(text)}}

private fun discoverApps(ctx:Context):List<AppEntry>{val pm=ctx.packageManager;val intent=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);return pm.queryIntentActivities(intent,PackageManager.MATCH_ALL).map{AppEntry(it.loadLabel(pm).toString(),it.activityInfo.packageName,it.loadIcon(pm))}.distinctBy{it.pkg}.sortedBy{it.name.lowercase()}}
private fun launch(ctx:Context,app:AppEntry){ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let{ctx.startActivity(it)}}
private fun drawableBitmap(d:Drawable):Bitmap{val w=(d.intrinsicWidth.takeIf{it>0}?:96).coerceAtMost(256);val h=(d.intrinsicHeight.takeIf{it>0}?:96).coerceAtMost(256);val b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);d.setBounds(0,0,w,h);d.draw(Canvas(b));return b}
private fun defaultPage(app:AppEntry,apps:List<AppEntry>)=if(apps.indexOf(app)<24)0 else 1
private fun readPlaced(p:android.content.SharedPreferences):List<PlacedApp> = try{val a=JSONArray(p.getString("placed","[]"));(0 until a.length()).map{PlacedApp(a.getJSONObject(it).getString("pkg"),a.getJSONObject(it).getInt("page"))}}catch(_:Exception){emptyList()}
private fun readFolders(p:android.content.SharedPreferences):List<FolderEntry> = try{val a=JSONArray(p.getString("folders","[]"));(0 until a.length()).map{val o=a.getJSONObject(it);FolderEntry(o.getString("id"),o.getString("name"),(0 until o.getJSONArray("packages").length()).map{o.getJSONArray("packages").getString(it)},o.getInt("page"))}}catch(_:Exception){emptyList()}
private fun readStringList(p:android.content.SharedPreferences,key:String):List<String> = try{val a=JSONArray(p.getString(key,"[]"));(0 until a.length()).map{a.getString(it)}}catch(_:Exception){emptyList()}
private fun readStringSet(p:android.content.SharedPreferences,key:String):Set<String> = p.getStringSet(key,emptySet())?:emptySet()
