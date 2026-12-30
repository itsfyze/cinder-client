package dev.cinder.fabric

import dev.cinder.fabric.ui.CinderTheme
import com.google.gson.JsonPrimitive
import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.Click
import net.minecraft.client.gui.DrawContext
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.gui.widget.ButtonWidget
import net.minecraft.text.Text
import kotlin.math.roundToInt

/** Responsive RGB/HSV/alpha editor shared by every color setting. */
internal class CinderRgbScreen(
    private val parent: Screen,
    private val module: ModuleSettings,
    private val setting: String,
    label: String,
    private val save: () -> Unit
) : Screen(Text.literal(label)), dev.cinder.fabric.ui.CinderOverlay {
    private val initialColor = module.value(setting) as Int
    private val rgbOnly = module.isRgbSetting(setting)
    private val naturalSupported = module.allowsNaturalColor(setting) || module.id == "ambience" && setting == "waterColor"
    private val alphaField = when {
        module.id == "chunk_scanner" && setting == "chunkColor" -> "chunkAlpha"
        module.id == "motion_scanner" && setting == "color" -> "colorAlpha"
        module.id == "motion_scanner" && setting == "busyColor" -> "busyAlpha"
        module.id == "bedrock_void_esp" && setting == "color" -> "opacity"
        module.keys.contains(setting + "Alpha") -> setting + "Alpha"
        else -> null
    }
    private val initialAlpha = (alphaField?.let { module.value(it) as? Number }?.toInt()
        ?: if (rgbOnly) 255 else initialColor ushr 24).coerceIn(0,255)
    private val initialRgb = initialColor and 0xFFFFFF
    private val model = dev.cinder.basefinding.setting.ColorSetting(setting, "",
        dev.cinder.basefinding.render.Color.fromPacked(((if (module.id == "player_esp" && setting == "color" && module.value("mode") in setOf(dev.cinder.visuals.PlayerEspModule.Mode.GLOW, dev.cinder.visuals.PlayerEspModule.Mode.SHADER)) 255 else initialAlpha) shl 24) or initialRgb))
    private val opaquePlayerMask = module.id == "player_esp" && setting == "color" &&
        module.value("mode") in setOf(dev.cinder.visuals.PlayerEspModule.Mode.GLOW, dev.cinder.visuals.PlayerEspModule.Mode.SHADER)
    private val showAlpha = (!rgbOnly || alphaField != null) && !opaquePlayerMask
    private val channels = listOf("Red","Green","Blue","Hue","Saturation","Value") + if (showAlpha) listOf("Alpha") else emptyList()
    private var natural = naturalSupported && initialColor == -1
    private var left = 0
    private var panelWidth = 0
    private var bottom = 0
    private var top = 76
    private var rowHeight = 36
    private var compact = false
    private var doneY = 0
    private var buttonHeight = 20
    private var scroll = 0.0
    private var target = 0.0
    private var lastFrame = System.nanoTime()
    private var drag = -1
    private var dirty = false
    private lateinit var hexButton: ButtonWidget

    override fun init() {
        panelWidth = minOf(400,(width-16).coerceAtLeast(1))
        left = (width-panelWidth)/2
        compact = height < 120 || width < 180
        rowHeight = if (compact) 28 else 36
        buttonHeight = minOf(if (compact) 16 else 20, height.coerceAtLeast(1))
        val hexY = if (compact) 4 else 49
        top = hexY+buttonHeight+7
        doneY = minOf((height-buttonHeight-4).coerceAtLeast(0),top+channels.size*rowHeight+5)
        bottom = minOf(doneY-5,top+channels.size*rowHeight).coerceAtLeast(0)
        if (bottom < top || panelWidth < 45) top=bottom
        val available = (panelWidth-16).coerceAtLeast(1)
        val showNatural = naturalSupported && available >= 76
        val hexW = if(showNatural) (available-4)/2 else available
        if (hexY+buttonHeight+2 <= doneY && panelWidth >= 24) {
            hexButton = addDrawableChild(cinderButton(textRenderer, Text.literal(hexLabel()), left+8,hexY,hexW,buttonHeight) { openHex() })
            if(showNatural) addDrawableChild(cinderButton(textRenderer, Text.literal("Natural"), left+12+hexW,hexY,available-4-hexW,buttonHeight) {
                if(module.update(setting,JsonPrimitive(-1))) { natural=true;dirty=true;save();hexButton.message=Text.literal(hexLabel()) }
            })
        }
        val doneWidth = if (panelWidth >= 24) available else width.coerceAtLeast(1)
        val doneLeft = (width-doneWidth)/2
        addDrawableChild(cinderButton(textRenderer, Text.literal("Done"), doneLeft,doneY,doneWidth,buttonHeight, primary = true) { close() })
        target=target.coerceIn(0.0,limit())
        scroll=scroll.coerceIn(0.0,limit())
    }
    private fun limit()=if (bottom<=top) 0.0 else maxOf(0,channels.size*rowHeight-bottom+top).toDouble()
    private fun hexValue():String {
        val rgb=model.get().packed() and 0xFFFFFF
        return if(showAlpha) "#%06X%02X".format(rgb,model.channel(3)) else "#%06X".format(rgb)
    }
    private fun hexLabel()=if(natural) "Natural / Edit hex" else hexValue()+"  / Edit"
    private fun openHex() {
        MinecraftClient.getInstance().setScreen(CinderValueScreen(this,Text.literal("Hex color"),hexValue(),9,
            if(showAlpha) "#RRGGBB or #RRGGBBAA (alpha last)" else "#RGB or #RRGGBB") { input ->
            val hex=input.trim().removePrefix("#")
            val valid=hex.matches(Regex(if(showAlpha) "[0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8}" else "[0-9a-fA-F]{3}|[0-9a-fA-F]{6}"))
            if(!valid || !model.setHex(input)) false else { applyModel();save();true }
        })
    }
    private fun applyModel() {
        natural=false
        val packed=model.get().packed()
        val stored = when {
            rgbOnly -> packed and 0xFFFFFF
            opaquePlayerMask -> (initialColor and 0xFF000000.toInt()) or (packed and 0xFFFFFF)
            else -> packed
        }
        module.update(setting,JsonPrimitive(stored))
        alphaField?.let {
            val value=module.value(it)
            if(value is Int) module.update(it,JsonPrimitive(model.channel(3)))
            else module.update(it,JsonPrimitive(model.channel(3)/255.0))
        }
        dirty=true
        if(::hexButton.isInitialized) hexButton.message=Text.literal(hexLabel())
    }
    private fun fraction(i:Int):Double=when(i){
        in 0..2 -> model.channel(i)/255.0
        in 3..5 -> model.hsv()[i-3].toDouble()
        else -> model.channel(3)/255.0
    }
    private fun channelLabel(i:Int):String {
        val scale=if(i==3)360 else if(i in 4..5)100 else 255
        return channels[i]+"  "+(fraction(i)*scale).roundToInt()+(if(i in 4..5)"%" else if(i==3)" deg" else "")
    }
    private fun row(i:Int)=Rect(left+8,top+i*rowHeight-scroll.toInt()+2,panelWidth-20,rowHeight-4)
    private fun bar(r:Rect)=Rect(r.x+9,r.bottom-13,r.w-18,5)
    private fun channelColor(i:Int,t:Float):Int {
        val rgb=model.get().packed() and 0xFFFFFF
        return when(i){
            0 -> ((t*255).roundToInt() shl 16) or (rgb and 0xFFFF) or 0xFF000000.toInt()
            1 -> ((t*255).roundToInt() shl 8) or (rgb and 0xFF00FF) or 0xFF000000.toInt()
            2 -> (t*255).roundToInt() or (rgb and 0xFFFF00) or 0xFF000000.toInt()
            3 -> java.awt.Color.HSBtoRGB(t,1f,1f)
            4 -> java.awt.Color.HSBtoRGB(model.hsv()[0],t,model.hsv()[2])
            5 -> java.awt.Color.HSBtoRGB(model.hsv()[0],model.hsv()[1],t)
            else -> ((t*255).roundToInt() shl 24) or rgb
        }
    }
    override fun render(context:DrawContext,mouseX:Int,mouseY:Int,delta:Float){
        val now=System.nanoTime()
        scroll+=(target-scroll)*(1-kotlin.math.exp(-24.0*((now-lastFrame)/1e9).coerceIn(0.0,.05)))
        lastFrame=now
        context.fill(0,0,width,height,0xD0101018.toInt())
        if (height>8 && panelWidth>8) {
            context.cinderPanel(textRenderer, Rect(left, 4, panelWidth, minOf(height - 8, doneY + buttonHeight + 1)), if (compact) "" else title.string)
        }
        if (!compact) {
            for(y in 0 until 3)for(x in 0 until 8){
                val a=if((x+y)%2==0)0xFFB0B0B0.toInt() else 0xFF555555.toInt()
                context.fill(left+8+x*7,25+y*7,left+15+x*7,32+y*7,a)
            }
            context.fill(left+8,25,left+64,46,model.get().packed())
            context.drawText(textRenderer,if(natural)"Natural color" else hexValue(),left+73,31,CinderTheme.TEXT,false)
        }
        if (bottom<=top) { super.render(context,mouseX,mouseY,delta); return }
        context.enableScissor(left+4,top,left+panelWidth-4,bottom)
        try{
            for(i in channels.indices){
                val r=row(i)
                if(r.bottom<=top || r.y>=bottom)continue
                val hover=r.contains(mouseX.toDouble(),mouseY.toDouble()) && mouseY in top until bottom
                context.rounded(r,if(hover)CinderTheme.selection() else CinderTheme.INSET)
                context.drawText(textRenderer,channelLabel(i),r.x+8,r.y+5,CinderTheme.TEXT,false)
                val b=bar(r)
                context.paint(b,CinderTheme.BORDER)
                val segments=minOf(32,b.w.coerceAtLeast(1))
                for(k in 0 until segments){
                    val x1=b.x+k*b.w/segments
                    val x2=b.x+(k+1)*b.w/segments
                    if(i==6) context.fill(x1,b.y,x2,b.bottom,if(k%2==0)0xFF999999.toInt() else 0xFF333333.toInt())
                    context.fill(x1,b.y,x2,b.bottom,channelColor(i,k.toFloat()/maxOf(1,segments-1)))
                }
                val x=b.x+(b.w*fraction(i)).roundToInt()
                context.fill(x-2,b.y-3,x+3,b.bottom+3,CinderTheme.TEXT)
            }
        }finally{context.disableScissor()}
        if(limit()>0){
            val h=bottom-top
            val thumb=(h*h/(h+limit())).toInt().coerceIn(minOf(8,h),h)
            val y=top+((h-thumb)*scroll/limit()).toInt()
            context.fill(left+panelWidth-7,y,left+panelWidth-4,y+thumb,CinderTheme.readable())
        }
        super.render(context,mouseX,mouseY,delta)
    }
    private fun change(i:Int,x:Double){
        val b=bar(row(i))
        val f=((x-b.x)/b.w.coerceAtLeast(1)).coerceIn(0.0,1.0)
        when(i){
            in 0..2 -> model.setChannel(i,(f*255).roundToInt())
            in 3..5 -> {val hsv=model.hsv();hsv[i-3]=f.toFloat();model.setHsv(hsv[0],hsv[1],hsv[2])}
            else -> model.setAlpha((f*255).roundToInt())
        }
        applyModel()
    }
    override fun mouseClicked(click:Click,doubled:Boolean):Boolean{
        if(super.mouseClicked(click,doubled))return true
        if(click.y()<top || click.y()>=bottom)return false
        val i=channels.indices.firstOrNull{row(it).contains(click.x(),click.y())}?:return false
        drag=i;change(i,click.x());return true
    }
    override fun mouseDragged(click:Click,offsetX:Double,offsetY:Double):Boolean{
        if(drag>=0){change(drag,click.x());return true}
        return super.mouseDragged(click,offsetX,offsetY)
    }
    override fun mouseReleased(click:Click):Boolean{
        if(drag>=0){drag=-1;if(dirty)save();return true}
        return super.mouseReleased(click)
    }
    override fun mouseScrolled(x:Double,y:Double,horizontal:Double,vertical:Double):Boolean{
        if(y>=top && y<bottom){target=(target-vertical*rowHeight*2).coerceIn(0.0,limit());return true}
        return super.mouseScrolled(x,y,horizontal,vertical)
    }
    override fun removed(){if(dirty)save()}
    override fun close(){MinecraftClient.getInstance().setScreen(parent)}
    override fun shouldPause()=false
}
