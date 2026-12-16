package com.azuki.gardensim;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

public class GardenGameView extends View {
    private static final int PLOTS = 12;
    private static final String[] CROPS = {"Carrot", "Tomato", "Wheat", "Pumpkin"};
    private static final int[] SEED_COST = {5, 12, 8, 20};
    private static final int[] SELL_VALUE = {14, 32, 21, 55};
    private static final long[] GROW_TIME = {45000L, 90000L, 65000L, 150000L};

    private final Paint p = new Paint();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final SharedPreferences save;
    private final long[] plantedAt = new long[PLOTS];
    private final int[] cropType = new int[PLOTS];
    private final int[] seedCount = new int[CROPS.length];
    private int coins = 100;
    private int selectedSeed;
    private int selectedPlot = -1;
    private int panel = 0; // 0 garden, 1 shop, 2 sell, 3 inventory
    private float downX, downY, cameraX, cameraY;
    private boolean dragging;
    private boolean intro = true;
    private long introAt = System.currentTimeMillis();
    private boolean paused;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!paused) {
                invalidate();
                handler.postDelayed(this, 250L);
            }
        }
    };

    public GardenGameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        p.setAntiAlias(false);
        p.setFilterBitmap(false);
        save = context.getSharedPreferences("garden_sim_save", Context.MODE_PRIVATE);
        loadGame();
        handler.post(tick);
    }

    public void pauseGame() { paused = true; handler.removeCallbacks(tick); saveGame(); }
    public void resumeGame() { paused = false; handler.removeCallbacks(tick); handler.post(tick); }
    @Override protected void onDetachedFromWindow() { handler.removeCallbacks(tick); saveGame(); super.onDetachedFromWindow(); }

    private void loadGame() {
        coins = save.getInt("coins", 100);
        for (int i=0;i<PLOTS;i++) {
            plantedAt[i] = save.getLong("plant_time_"+i, 0L);
            cropType[i] = save.getInt("crop_type_"+i, -1);
        }
        for (int i=0;i<CROPS.length;i++) seedCount[i] = save.getInt("seed_"+i, i==0?5:0);
    }
    private void saveGame() {
        SharedPreferences.Editor e=save.edit().putInt("coins",coins);
        for(int i=0;i<PLOTS;i++){e.putLong("plant_time_"+i,plantedAt[i]);e.putInt("crop_type_"+i,cropType[i]);}
        for(int i=0;i<CROPS.length;i++) e.putInt("seed_"+i,seedCount[i]);
        e.apply();
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        c.drawColor(0xFF7AAE52);
        if (getWidth()==0 || getHeight()==0) return;
        if (intro && System.currentTimeMillis()-introAt<1800L) { drawIntro(c); return; }
        intro=false;
        drawGame(c);
    }

    private void drawIntro(Canvas c) {
        fill(c,0,0,getWidth(),getHeight(),0xFF477A42);
        text(c,"GARDEN SIMULATOR",getWidth()/2f,getHeight()*.42f,34,0xFFFFE9A8,true,true);
        text(c,"AZUKI DAN",getWidth()/2f,getHeight()*.52f,16,0xFFFFFFFF,true,true);
        fill(c,getWidth()*.35f,getHeight()*.62f,getWidth()*.65f,getHeight()*.64f,0xFF24452B);
        fill(c,getWidth()*.35f,getHeight()*.62f,getWidth()*(.35f+.30f*Math.min(1f,(System.currentTimeMillis()-introAt)/1800f)),getHeight()*.64f,0xFFB9D957);
    }

    private void drawGame(Canvas c) {
        drawWorld(c);
        drawTopBar(c);
        drawBottomBar(c);
        if(panel!=0) drawPanel(c);
        if(selectedPlot>=0 && panel==0) drawPlotHint(c);
    }

    private void drawWorld(Canvas c) {
        int w=getWidth(),h=getHeight();
        fill(c,0,0,w,h,0xFF78A94D);
        // Checker grass texture.
        for(int y=90;y<h-70;y+=32) for(int x=0;x<w;x+=48) {
            if(((x/48)+(y/32))%2==0) fill(c,x,y,x+24,y+16,0xFF80B456);
            else fill(c,x+20,y+12,x+42,y+24,0xFF6F9E47);
        }
        int cols=4, rows=3;
        float cellW=Math.min(112f,(w-100f)/cols);
        float cellH=Math.min(92f,(h-180f)/rows);
        float totalW=cols*cellW, totalH=rows*cellH;
        float left=(w-totalW)/2f+cameraX, top=(h-totalH)/2f+20+cameraY;
        for(int i=0;i<PLOTS;i++) {
            int col=i%cols,row=i/cols;
            float x=left+col*cellW,y=top+row*cellH;
            fill(c,x+4,y+7,x+cellW-5,y+cellH-5,0xFF60432E);
            fill(c,x+8,y+10,x+cellW-9,y+cellH-11,0xFF875B39);
            for(int k=0;k<5;k++) fill(c,x+13+k*15,y+18,x+20+k*15,y+21,0xFFB07A4A);
            if(cropType[i]>=0) drawCrop(c,i,x+cellW/2f,y+cellH/2f);
            else {
                text(c,"+",x+cellW/2f,y+cellH/2f+8,27,0xFFDDBB83,true,true);
                text(c,"EMPTY",x+cellW/2f,y+cellH-15,9,0xFFE6D2AE,true,true);
            }
        }
        text(c,"YOUR GARDEN",w/2f,83,15,0xFFFFFFFF,true,true);
    }

    private void drawCrop(Canvas c,int index,float x,float y) {
        int type=cropType[index];
        long age=Math.max(0,System.currentTimeMillis()-plantedAt[index]);
        float progress=Math.min(1f,age/(float)GROW_TIME[type]);
        int stage=progress>=1?3:progress>=.55?2:progress>=.18?1:0;
        if(stage==0) {
            fill(c,x-5,y+4,x+5,y+9,0xFFE2B46C);
        } else {
            int stem=stage==1?17:stage==2?27:35;
            fill(c,x-3,y-stem,x+3,y+9,0xFF39763A);
            fill(c,x-18,y-stem+7,x-3,y-stem+16,0xFF65B54B);
            fill(c,x+3,y-stem+1,x+18,y-stem+11,0xFF4E9C3F);
            fill(c,x-14,y-stem+12,x-4,y-stem+20,0xFF4E9C3F);
            if(stage==3) {
                int fruit=type==0?0xFFE77C2D:type==1?0xFFD84A3D:type==2?0xFFE4BC3C:0xFFE58A36;
                fill(c,x-10,y+1,x+10,y+16,fruit);
                fill(c,x-4,y-5,x+4,y+3,0xFF4A9C3F);
            }
        }
        text(c,stage==3?"READY":(int)(progress*100)+"%",x,y+31,10,stage==3?0xFFFFE58A:0xFFFFFFFF,true,true);
    }

    private void drawTopBar(Canvas c) {
        fill(c,10,10,250,62,0xEE203A27);
        text(c,"GARDEN SIMULATOR",22,32,16,0xFFFFE8B0,true,false);
        text(c,"LEVEL 1  •  HOME GARDEN",22,49,9,0xFFBBD6A0,false,false);
        fill(c,getWidth()-140,10,getWidth()-10,62,0xEE203A27);
        text(c,"✦  "+coins+" COINS",getWidth()-75,39,15,0xFFFFD75D,true,true);
    }

    private void drawBottomBar(Canvas c) {
        float y=getHeight()-61;
        fill(c,10,y,getWidth()-10,getHeight()-9,0xF0203927);
        String[] labels={"GARDEN","SHOP","SELL","BAG"};
        float bw=(getWidth()-36)/4f;
        for(int i=0;i<4;i++) {
            float x=14+i*bw;
            boolean active=(i==0&&panel==0)||(i==1&&panel==1)||(i==2&&panel==2)||(i==3&&panel==3);
            fill(c,x,y+4,x+bw-5,getHeight()-15,active?0xFFB9783D:0xFF385C37);
            text(c,labels[i],x+(bw-5)/2f,y+31,13,0xFFFFF0CB,true,true);
        }
    }

    private void drawPanel(Canvas c) {
        float w=Math.min(430,getWidth()-34),h=Math.min(330,getHeight()-130);
        float x=(getWidth()-w)/2f,y=(getHeight()-h)/2f;
        fill(c,x+5,y+6,x+w+5,y+h+6,0x99000000);
        fill(c,x,y,x+w,y+h,0xFF3C5A37);
        fill(c,x+5,y+5,x+w-5,y+45,0xFF70482E);
        String title=panel==1?"SEED SHOP":panel==2?"HARVEST & SELL":"INVENTORY";
        text(c,title,x+18,y+31,20,0xFFFFE6A4,true,false);
        fill(c,x+w-39,y+11,x+w-10,y+39,0xFF9C563C);
        text(c,"X",x+w-25,y+31,17,0xFFFFFFFF,true,true);
        for(int i=0;i<CROPS.length;i++) {
            float iy=y+58+i*55;
            fill(c,x+12,iy,x+w-12,iy+47,(panel==3 && selectedSeed==i)?0xFF6B7840:0xFF29452F);
            text(c,CROPS[i],x+25,iy+19,15,0xFFFFFFFF,true,false);
            text(c,panel==1?"SEEDS "+seedCount[i]+"  •  "+SEED_COST[i]+" COINS":("SEEDS "+seedCount[i]+(selectedSeed==i?"  •  SELECTED":"")),x+25,iy+36,10,0xFFBBD6A0,false,false);
            if(panel==1) {
                fill(c,x+w-102,iy+7,x+w-22,iy+39,0xFFB9783D);
                text(c,"BUY",x+w-62,iy+28,13,0xFFFFFFFF,true,true);
            }
        }
        if(panel==2) text(c,"Tap a ripe crop in your garden to harvest it.",x+w/2,y+h-14,10,0xFFFFE8B0,false,true);
        if(panel==3) text(c,"Seeds are stored here. Harvests are sold from plots.",x+w/2,y+h-14,10,0xFFFFE8B0,false,true);
    }

    private void drawPlotHint(Canvas c) {
        if(selectedPlot<0)return;
        text(c,cropType[selectedPlot]<0?"Tap an empty plot to plant":"Tap the crop to harvest when ready",getWidth()/2f,getHeight()-78,12,0xFFFFFFFF,true,true);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if(intro) return true;
        float x=e.getX(),y=e.getY();
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=x;downY=y;dragging=true;return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE && dragging) {
            if(panel==0 && downY>70 && downY<getHeight()-70) {
                cameraX+=x-downX;cameraY+=y-downY;downX=x;downY=y;invalidate();
            }
            return true;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP) {
            dragging=false;
            float bottom=getHeight()-61;
            if(y>=bottom) {
                int tab=Math.min(3,Math.max(0,(int)((x-14)/((getWidth()-36)/4f))));
                panel=tab;selectedPlot=-1;invalidate();return true;
            }
            if(panel!=0) { handlePanelTap(x,y); invalidate(); return true; }
            handleGardenTap(x,y);invalidate();return true;
        }
        return true;
    }

    private void handlePanelTap(float x,float y) {
        float w=Math.min(430,getWidth()-34),h=Math.min(330,getHeight()-130);
        float left=(getWidth()-w)/2f,top=(getHeight()-h)/2f;
        if(x>left+w-48 && y<top+48){panel=0;return;}
        if(panel==1) {
            int index=(int)((y-(top+58))/55f);
            if(index>=0&&index<CROPS.length&&x>left+w-115) {
                if(coins>=SEED_COST[index]){coins-=SEED_COST[index];seedCount[index]++;saveGame();}
            }
        }
    }

    private void handleGardenTap(float x,float y) {
        int cols=4,rows=3;
        float cw=Math.min(112f,(getWidth()-100f)/cols),ch=Math.min(92f,(getHeight()-180f)/rows);
        float left=(getWidth()-cols*cw)/2f+cameraX,top=(getHeight()-rows*ch)/2f+20+cameraY;
        int col=(int)((x-left)/cw),row=(int)((y-top)/ch);
        if(col<0||col>=cols||row<0||row>=rows)return;
        int index=row*cols+col;selectedPlot=index;
        if(cropType[index]<0) {
            if(seedCount[selectedSeed]>0){seedCount[selectedSeed]--;cropType[index]=selectedSeed;plantedAt[index]=System.currentTimeMillis();saveGame();}
        } else {
            int type=cropType[index];
            if(System.currentTimeMillis()-plantedAt[index]>=GROW_TIME[type]) {
                coins+=SELL_VALUE[type];cropType[index]=-1;plantedAt[index]=0;saveGame();
            }
        }
    }

    private void fill(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,p);}
    private void text(Canvas c,String s,float x,float y,float size,int color,boolean bold,boolean center){
        p.setColor(color);p.setTextSize(size);p.setFakeBoldText(bold);p.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,p);p.setTextAlign(Paint.Align.LEFT);
    }
}
