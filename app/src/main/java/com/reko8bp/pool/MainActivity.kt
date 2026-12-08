package com.reko8bp.pool

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.graphics.*
import android.view.MotionEvent
import kotlin.math.*
import kotlin.random.Random

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility =
            (View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        setContentView(PoolView(this))
    }
}

private data class Ball(
    var x: Float, var y: Float, var vx: Float = 0f, var vy: Float = 0f,
    val number: Int, var pocketed: Boolean = false
)

class PoolView(context: android.content.Context) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val balls = mutableListOf<Ball>()
    private val table = RectF()
    private val pockets = mutableListOf<Pair<Float, Float>>()
    private val ballR = 10.5f
    private var scale = 1f
    private var offX = 0f
    private var offY = 0f
    private var dragging = false
    private var dragX = 0f
    private var dragY = 0f
    private var moving = false
    private var playerTurn = true
    private var gameOver = false
    private var message = "YOUR TURN  •  DRAG BACK, THEN RELEASE"
    private var playerScore = 0
    private var aiScore = 0
    private var lastTime = 0L
    private val W = 1000f
    private val H = 560f
    private val left = 92f
    private val top = 78f
    private val right = 908f
    private val bottom = 482f
    private val colors = intArrayOf(
        Color.WHITE, Color.YELLOW, Color.BLUE, Color.RED, Color.MAGENTA,
        Color.rgb(255,140,0), Color.GREEN, Color.rgb(125,35,180),
        Color.BLACK, Color.YELLOW, Color.BLUE, Color.RED, Color.MAGENTA,
        Color.rgb(255,140,0), Color.GREEN, Color.rgb(125,35,180)
    )

    init { isFocusable = true; resetGame() }

    private fun resetGame() {
        balls.clear()
        balls.add(Ball(260f, 280f, number = 0))
        val startX = 650f
        val startY = 280f
        var n = 1
        for (row in 0..4) {
            for (col in 0..row) {
                val x = startX + row * (ballR * 2.05f)
                val y = startY + (col - row / 2f) * (ballR * 2.08f)
                balls.add(Ball(x, y, number = n++))
            }
        }
        playerTurn = true
        gameOver = false
        moving = false
        playerScore = 0
        aiScore = 0
        message = "YOUR TURN  •  DRAG BACK, THEN RELEASE"
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sx = width / W
        val sy = height / H
        scale = min(sx, sy)
        offX = (width - W * scale) / 2f
        offY = (height - H * scale) / 2f
        canvas.save()
        canvas.translate(offX, offY)
        canvas.scale(scale, scale)

        p.color = Color.rgb(10, 17, 24); canvas.drawColor(p.color)
        // Header
        p.color = Color.rgb(13, 28, 39); canvas.drawRoundRect(18f, 14f, 982f, 62f, 16f, 16f, p)
        p.color = Color.rgb(35, 220, 207); p.textSize = 25f; p.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        canvas.drawText("REKO8BP", 38f, 45f, p)
        p.color = Color.WHITE; p.textSize = 17f; p.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText("OFFLINE POOL", 180f, 43f, p)
        p.textSize = 16f
        canvas.drawText("YOU  $playerScore", 690f, 43f, p)
        canvas.drawText("AI  $aiScore", 815f, 43f, p)

        // Pool table: wood cabinet, metal sights, rubber cushions and tournament cloth.
        p.color = Color.rgb(45, 25, 17)
        canvas.drawRoundRect(43f, 61f, 957f, 501f, 31f, 31f, p)
        p.color = Color.rgb(116, 68, 36)
        canvas.drawRoundRect(49f, 58f, 951f, 496f, 27f, 27f, p)
        p.color = Color.rgb(78, 43, 26)
        canvas.drawRoundRect(61f, 68f, 939f, 488f, 21f, 21f, p)
        // Inner cushion bed
        p.color = Color.rgb(17, 61, 49)
        canvas.drawRoundRect(73f, 72f, 927f, 488f, 17f, 17f, p)
        p.color = Color.rgb(24, 111, 79)
        canvas.drawRoundRect(left, top, right, bottom, 5f, 5f, p)
        // Subtle cloth shading
        p.color = Color.argb(18, 230, 255, 240)
        canvas.drawRect(left+2f, top+2f, right-2f, bottom-2f, p)

        // Six pocket centers; corner pockets are cut into the jaws.
        pockets.clear()
        val pr = 22f
        val pts = listOf(left to top, (left+right)/2f to top,
            right to top, left to bottom, (left+right)/2f to bottom,
            right to bottom)
        for ((x,y) in pts) {
            // dark pocket throat and bevel
            p.color = Color.rgb(8, 7, 6)
            canvas.drawCircle(x, y, pr+5f, p)
            p.color = Color.rgb(2, 3, 4)
            canvas.drawCircle(x, y, pr, p)
            p.color = Color.argb(100, 255,255,255)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f
            canvas.drawCircle(x, y, pr+2f, p)
            p.style = Paint.Style.FILL
        }

        // Cushion rails and diamond sights along both long rails.
        p.color = Color.rgb(9, 73, 54)
        canvas.drawRect(left+27f, top-8f, right-27f, top+5f, p)
        canvas.drawRect(left+27f, bottom-5f, right-27f, bottom+8f, p)
        canvas.drawRect(left-8f, top+27f, left+5f, bottom-27f, p)
        canvas.drawRect(right-5f, top+27f, right+8f, bottom-27f, p)
        p.color = Color.rgb(226, 205, 157)
        val sightCount = 7
        for (i in 0 until sightCount) {
            val x = left + 80f + i * ((right-left-160f)/(sightCount-1))
            val pathTop = Path().apply { moveTo(x, 66f); lineTo(x-5f, 72f); lineTo(x+5f,72f); close() }
            val pathBottom = Path().apply { moveTo(x,494f); lineTo(x-5f,488f); lineTo(x+5f,488f); close() }
            canvas.drawPath(pathTop,p); canvas.drawPath(pathBottom,p)
        }
        for (i in 0..3) {
            val y = top + 75f + i * 90f
            canvas.drawCircle(66f,y,3.5f,p)
            canvas.drawCircle(934f,y,3.5f,p)
        }
        // Table center and head-string markers, kept very subtle.
        p.color = Color.argb(38, 240,255,245)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f
        canvas.drawCircle(300f,280f,2.5f,p)
        canvas.drawCircle(650f,280f,2.5f,p)
        canvas.drawLine(300f,top+3f,300f,bottom-3f,p)
        p.style = Paint.Style.FILL

        // Aim guide (practice guide only inside this standalone game)
        val cue = balls.firstOrNull { it.number == 0 && !it.pocketed }
        if (cue != null && playerTurn && !moving && !gameOver) {
            if (dragging) {
                val dx = cue.x - dragX
                val dy = cue.y - dragY
                val len = hypot(dx,dy).coerceAtLeast(1f)
                p.color = Color.argb(210,255,255,255); p.strokeWidth = 2.5f
                p.pathEffect = DashPathEffect(floatArrayOf(9f,7f),0f)
                canvas.drawLine(cue.x,cue.y,cue.x+dx/len*300f,cue.y+dy/len*300f,p)
                p.pathEffect = null
                p.color = Color.argb(90,255,255,255); canvas.drawLine(cue.x,cue.y,dragX,dragY,p)
            } else {
                p.color = Color.argb(90,255,255,255); p.strokeWidth = 2f
                canvas.drawCircle(cue.x,cue.y,ballR+7,p)
            }
        }

        for (b in balls) if (!b.pocketed) drawBall(canvas,b)

        // Bottom instruction panel
        p.color = Color.rgb(13,28,39); canvas.drawRoundRect(18f, 510f, 982f, 550f, 12f,12f,p)
        p.color = if (gameOver) Color.YELLOW else Color.rgb(190,225,225)
        p.textSize = 15f; p.typeface = Typeface.DEFAULT_BOLD
        canvas.drawText(message, 35f, 536f, p)
        p.color = Color.rgb(35,220,207); canvas.drawRoundRect(865f,515f,970f,545f,9f,9f,p)
        p.color = Color.rgb(4,25,29); p.textSize = 14f
        canvas.drawText("RESET", 886f,535f,p)
        canvas.restore()
        if (moving) {
            stepPhysics()
            if (balls.none { !it.pocketed && (abs(it.vx)+abs(it.vy) > 0.04f) }) finishGame()
            else postInvalidateOnAnimation()
        }
    }

    private fun drawBall(c: Canvas, b: Ball) {
        val col = colors[b.number]
        p.color = Color.argb(70,0,0,0); c.drawCircle(b.x+3,b.y+4,ballR+1,p)
        p.color = col; c.drawCircle(b.x,b.y,ballR,p)
        p.color = Color.argb(110,255,255,255); c.drawCircle(b.x-4,b.y-5,ballR*.38f,p)
        if (b.number != 0) {
            p.color = Color.WHITE; c.drawCircle(b.x,b.y,6.8f,p)
            p.color = Color.BLACK; p.textSize = 8f; p.typeface = Typeface.DEFAULT_BOLD
            val s = b.number.toString()
            c.drawText(s,b.x-p.measureText(s)/2f,b.y+3f,p)
        }
        p.color = Color.argb(80,0,0,0); c.drawCircle(b.x,b.y,ballR,p)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = (e.x-offX)/scale
        val y = (e.y-offY)/scale
        if (e.action == MotionEvent.ACTION_DOWN) {
            if (x > 855f && y > 505f) { resetGame(); return true }
            if (playerTurn && !moving && !gameOver) {
                val cue = balls.firstOrNull { it.number == 0 && !it.pocketed } ?: return true
                dragging = true; dragX=x; dragY=y; invalidate()
            }
            return true
        }
        if (e.action == MotionEvent.ACTION_MOVE && dragging) {
            dragX=x; dragY=y; invalidate(); return true
        }
        if (e.action == MotionEvent.ACTION_UP && dragging) {
            dragging=false
            val cue = balls.firstOrNull { it.number == 0 && !it.pocketed }
            if (cue != null) {
                val dx = cue.x-x; val dy=cue.y-y
                val len = hypot(dx,dy)
                if (len > 8f) {
                    val power = (len*0.075f).coerceIn(1f,18f)
                    cue.vx = dx/len*power
                    cue.vy = dy/len*power
                    moving=true; lastTime=System.nanoTime()
                    message="SHOT IN MOTION..."
                    postInvalidateOnAnimation()
                }
            }
            invalidate(); return true
        }
        return true
    }

    override fun computeScroll() { super.computeScroll() }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); postInvalidateOnAnimation() }

    override fun onDrawForeground(canvas: Canvas?) { super.onDrawForeground(canvas) }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) { super.onWindowFocusChanged(hasWindowFocus) }

    private fun stepPhysics() {
        val active = balls.filter { !it.pocketed }
        val sub = 3
        repeat(sub) {
            for (b in active) {
                b.x += b.vx/sub; b.y += b.vy/sub
                // friction
                b.vx *= 0.993f; b.vy *= 0.993f
                if (abs(b.vx)+abs(b.vy) < 0.035f) { b.vx=0f; b.vy=0f }
                // rails with pocket openings
                if (b.x-ballR < left || b.x+ballR > right) {
                    val nearPocket = pockets.any { (px,py) -> abs(py-b.y)<31f && abs(px-b.x)<55f }
                    if (!nearPocket) { b.x=b.x.coerceIn(left+ballR,right-ballR); b.vx *= -0.88f }
                }
                if (b.y-ballR < top || b.y+ballR > bottom) {
                    val nearPocket = pockets.any { (px,py) -> abs(px-b.x)<31f && abs(py-b.y)<55f }
                    if (!nearPocket) { b.y=b.y.coerceIn(top+ballR,bottom-ballR); b.vy *= -0.88f }
                }
                for ((px,py) in pockets) {
                    if (hypot(b.x-px,b.y-py) < 20f) {
                        b.pocketed=true; b.vx=0f; b.vy=0f
                        if (b.number==0) message="SCRATCH! CUE BALL POCKETED"
                        else if (playerTurn) playerScore++ else aiScore++
                        break
                    }
                }
            }
            for (i in active.indices) for (j in i+1 until active.size) {
                val a=active[i]; val b=active[j]
                if (a.pocketed || b.pocketed) continue
                val dx=b.x-a.x; val dy=b.y-a.y
                val d=hypot(dx,dy)
                val minD=ballR*2
                if (d in 0.01f..minD) {
                    val nx=dx/d; val ny=dy/d
                    val overlap=minD-d
                    a.x-=nx*overlap*.5f; a.y-=ny*overlap*.5f
                    b.x+=nx*overlap*.5f; b.y+=ny*overlap*.5f
                    val rel=(a.vx-b.vx)*nx+(a.vy-b.vy)*ny
                    if (rel>0) {
                        val impulse=rel*.94f
                        a.vx-=impulse*nx; a.vy-=impulse*ny
                        b.vx+=impulse*nx; b.vy+=impulse*ny
                    }
                }
            }
        }
    }

    private fun aiShot() {
        val cue=balls.firstOrNull { it.number==0 && !it.pocketed }
        val target=balls.firstOrNull { it.number in 1..15 && !it.pocketed }
        if (cue==null || target==null) { finishGame(); return }
        val dx=target.x-cue.x; val dy=target.y-cue.y
        val d=hypot(dx,dy).coerceAtLeast(1f)
        val angle=Random.nextFloat()*.22f-.11f
        val cs=cos(angle); val sn=sin(angle)
        val vx=(dx/d*cs-dy/d*sn)*Random.nextFloat().plus(.72f)*9f
        val vy=(dy/d*cs+dx/d*sn)*Random.nextFloat().plus(.72f)*9f
        cue.vx=vx; cue.vy=vy
        moving=true; lastTime=System.nanoTime()
        message="AI IS PLAYING..."
        postInvalidateOnAnimation()
    }

    private fun finishGame() {
        moving=false
        val remaining=balls.count { it.number in 1..15 && !it.pocketed }
        if (remaining==0) {
            gameOver=true
            message=if(playerScore>=aiScore) "YOU WIN!  •  TAP RESET TO PLAY AGAIN" else "AI WINS  •  TAP RESET TO PLAY AGAIN"
        } else {
            playerTurn=!playerTurn
            message=if(playerTurn) "YOUR TURN  •  DRAG BACK, THEN RELEASE" else "AI TURN..."
            if (!playerTurn) postDelayed({ if (!gameOver && !moving) aiShot() },650)
        }
        invalidate()
    }

}
