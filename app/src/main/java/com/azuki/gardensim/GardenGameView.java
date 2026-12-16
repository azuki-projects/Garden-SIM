package com.azuki.gardensim;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;

public class GardenGameView extends View {
    private static final int START_PLOTS=12, MAX_PLOTS=36, TYPES=4, COLS=4;
    private static final String[] NAMES={"Carrot","Tomato","Wheat","Pumpkin"};
    private static final int[] COST={5,12,8,20}, VALUE={14,32,21,55};
    private static final long[] GROW={45000L,90000L,65000L,150000L};
    private final Paint paint=new Paint();
    private final Rect src=new Rect(), dst=new Rect();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final SharedPreferences prefs;
    private Bitmap atlas;
    private final int[] crop=new int[MAX_PLOTS], seeds=new int[TYPES];
    private final long[] planted=new long[MAX_PLOTS];
    private int coins=100, selected=0, panel=0, selectedPlot=-1, plotCount=START_PLOTS;
    private float camX,camY,downX,downY,touchStartX,touchStartY;
    private boolean intro=true,paused,moved;
    private long introTime=System.currentTimeMillis();

    private final Runnable frame=new Runnable(){public void run(){if(!paused){invalidate();handler.postDelayed(this,250);}}};

    public GardenGameView(Context context){
        super(context);
        paint.setAntiAlias(false); paint.setFilterBitmap(false);
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
        prefs=context.getSharedPreferences("garden_sim_save",Context.MODE_PRIVATE);
        try{atlas=BitmapFactory.decodeStream(context.getAssets().open("sprites/kenney_tiny_farm.png"));}catch(Exception ignored){}
        load();handler.post(frame);
    }
    public void pauseGame(){paused=true;handler.removeCallbacks(frame);save();}
    public void resumeGame(){paused=false;handler.removeCallbacks(frame);handler.post(frame);}
    @Override protected void onDetachedFromWindow(){handler.removeCallbacks(frame);save();super.onDetachedFromWindow();}
    private void load(){coins=prefs.getInt("coins",100);plotCount=Math.max(START_PLOTS,Math.min(MAX_PLOTS,prefs.getInt("plot_count",START_PLOTS)));for(int i=0;i<MAX_PLOTS;i++){crop[i]=prefs.getInt("crop_type_"+i,-1);planted[i]=prefs.getLong("plant_time_"+i,0);}for(int i=0;i<TYPES;i++)seeds[i]=prefs.getInt("seed_"+i,i==0?5:0);}
    private void save(){SharedPreferences.Editor e=prefs.edit().putInt("coins",coins).putInt("plot_count",plotCount);for(int i=0;i<MAX_PLOTS;i++){e.putInt("crop_type_"+i,crop[i]);e.putLong("plant_time_"+i,planted[i]);}for(int i=0;i<TYPES;i++)e.putInt("seed_"+i,seeds[i]);e.apply();}

    @Override protected void onDraw(Canvas c){super.onDraw(c);if(getWidth()==0||getHeight()==0)return;if(intro&&System.currentTimeMillis()-introTime<2100){drawIntro(c);return;}intro=false;drawGarden(c);drawHeader(c);drawNav(c);if(panel!=0)drawPanel(c);}
    private void drawIntro(Canvas c){rect(c,0,0,getWidth(),getHeight(),0xff355c36);sprite(c,0,getWidth()/2-48,getHeight()/2-48,96,96);label(c,"GARDEN SIMULATOR",getWidth()/2,getHeight()*.72f,28,0xffffe8a6,true,true);label(c,"A GAME BY AZUKI DAN",getWidth()/2,getHeight()*.79f,11,0xffffffff,true,true);}
    private void sprite(Canvas c,int id,float x,float y,float w,float h){if(atlas==null)return;int sx=(id%12)*16,sy=(id/12)*16;src.set(sx,sy,sx+16,sy+16);dst.set((int)x,(int)y,(int)(x+w),(int)(y+h));c.drawBitmap(atlas,src,dst,paint);}
    private void drawGarden(Canvas c){
        rect(c,0,0,getWidth(),getHeight(),0xff6d9b48);
        for(int y=0;y<getHeight();y+=32)for(int x=0;x<getWidth();x+=32)sprite(c,0,x,y,32,32);
        float cw=Math.min(118f,(getWidth()-90f)/COLS),ch=Math.min(78f,Math.max(62f,(getHeight()-145f)/3f));
        float left=(getWidth()-COLS*cw)/2f+camX,top=78+camY;
        for(int i=0;i<plotCount;i++){
            float x=left+(i%COLS)*cw,y=top+(i/COLS)*ch;
            rect(c,x+3,y+4,x+cw-3,y+ch-3,0xff4b3527);
            rect(c,x+7,y+8,x+cw-7,y+ch-7,0xff8b5d39);
            for(int k=0;k<4;k++)rect(c,x+12+k*17,y+14,x+18+k*17,y+17,0xffb77d4c);
            if(crop[i]<0){label(c,"+",x+cw/2,y+ch/2+7,25,0xffffd99b,true,true);label(c,"EMPTY",x+cw/2,y+ch-8,8,0xffffe7c5,true,true);}
            else{float progress=Math.min(1f,(System.currentTimeMillis()-planted[i])/(float)GROW[crop[i]]);float size=25+progress*20;sprite(c,78,x+cw/2-size/2,y+ch/2-size/2-3,size,size);label(c,progress>=1?"READY":(int)(progress*100)+"%",x+cw/2,y+ch-7,9,progress>=1?0xffffe47b:0xffffffff,true,true);}
            if(selectedPlot==i)outline(c,x+2,y+2,x+cw-2,y+ch-2,0xffffdf76,2);
        }
        label(c,"YOUR FARM  •  "+plotCount+" PLOTS",getWidth()/2,70,13,0xffffffff,true,true);
    }
    private void drawHeader(Canvas c){
        rect(c,10,10,250,62,0xee203526);label(c,"GARDEN SIMULATOR",22,32,15,0xffffe7a5,true,false);label(c,"HOME GARDEN  •  LEVEL "+(1+(plotCount-START_PLOTS)/6),22,49,9,0xffc3d8a5,false,false);
        rect(c,getWidth()-145,10,getWidth()-10,62,0xee203526);label(c,"✦ "+coins+" COINS",getWidth()-77,40,15,0xffffd45d,true,true);
        rect(c,getWidth()-145,68,getWidth()-10,94,0xff79502f);label(c,"EXPAND FARM",getWidth()-77,86,11,0xffffefc6,true,true);
    }
    private void drawNav(Canvas c){float y=getHeight()-60,bw=(getWidth()-36)/4f;String[] names={"GARDEN","SHOP","SELL","BAG"};rect(c,10,y,getWidth()-10,getHeight()-8,0xf0203526);for(int i=0;i<4;i++){float x=14+i*bw;rect(c,x,y+4,x+bw-5,getHeight()-14,panel==i?0xffb9783d:0xff41613b);label(c,names[i],x+(bw-5)/2,y+31,13,0xfffff0cc,true,true);}}
    private float panelX(){return (getWidth()-Math.min(460,getWidth()-30))/2f;}
    private float panelY(){return (getHeight()-Math.min(350,getHeight()-115))/2f;}
    private float panelW(){return Math.min(460,getWidth()-30);}
    private float panelH(){return Math.min(350,getHeight()-115);}
    private void drawPanel(Canvas c){
        float x=panelX(),y=panelY(),w=panelW(),h=panelH();
        rect(c,x+5,y+6,x+w+5,y+h+6,0x99000000);rect(c,x,y,x+w,y+h,0xff344f32);rect(c,x+4,y+4,x+w-4,y+47,0xff71492e);
        String title=panel==1?"SEED MARKET":panel==2?"HARVEST & SELL":panel==3?"SEED INVENTORY":"FARM EXPANSION";
        label(c,title,x+18,y+31,19,0xffffe6a4,true,false);rect(c,x+w-39,y+10,x+w-10,y+39,0xffa4553b);label(c,"X",x+w-24,y+31,16,0xffffffff,true,true);
        if(panel==1||panel==3){
            float rowH=Math.min(47f,(h-78f)/4f),rowStep=rowH+5f;
            for(int i=0;i<TYPES;i++){float iy=y+54+i*rowStep;rect(c,x+12,iy,x+w-12,iy+rowH,selected==i&&panel==3?0xff637641:0xff29442e);float iconSize=Math.min(34f,rowH-7f);sprite(c,78,x+19,iy+(rowH-iconSize)/2f,iconSize,iconSize);label(c,NAMES[i],x+62,iy+rowH*.42f,13,0xffffffff,true,false);label(c,"OWNED: "+seeds[i]+"   •   "+(panel==1?COST[i]+" COINS":"TAP TO SELECT"),x+62,iy+rowH*.78f,9,0xffc3d8a5,false,false);if(panel==1){rect(c,x+w-94,iy+5,x+w-18,iy+rowH-5,0xffb9783d);label(c,"BUY",x+w-56,iy+rowH*.67f,12,0xffffffff,true,true);}}
        }else if(panel==2){
            int ready=0;for(int i=0;i<plotCount;i++)if(crop[i]>=0&&System.currentTimeMillis()-planted[i]>=GROW[crop[i]])ready++;
            label(c,"RIPE CROPS READY: "+ready,x+w/2,y+94,17,0xffffe8a6,true,true);
            label(c,"Harvest a ripe crop by tapping it in your garden.",x+w/2,y+124,11,0xffe0e8d4,false,true);
            rect(c,x+35,y+155,x+w-35,y+207,0xffb9783d);label(c,"SELL ALL RIPE CROPS",x+w/2,y+187,15,0xffffffff,true,true);
            label(c,"Each crop is sold for its listed harvest value.",x+w/2,y+h-22,10,0xffc3d8a5,false,true);
        }else{
            int next=Math.min(MAX_PLOTS-plotCount,6),price=150+((plotCount-START_PLOTS)/6)*125;
            label(c,"UNLOCK MORE LAND",x+w/2,y+88,18,0xffffe8a6,true,true);
            label(c,"Current farm: "+plotCount+" / "+MAX_PLOTS+" plots",x+w/2,y+119,12,0xffe0e8d4,false,true);
            if(next>0){label(c,"Unlock "+next+" new plots",x+w/2,y+148,13,0xffffffff,true,true);label(c,"Expansion cost: "+price+" coins",x+w/2,y+170,12,0xffffd45d,true,true);rect(c,x+35,y+190,x+w-35,y+239,0xffb9783d);label(c,"BUY LAND",x+w/2,y+221,16,0xffffffff,true,true);}
            else label(c,"Your farm has reached maximum size.",x+w/2,y+160,12,0xffe0e8d4,false,true);
        }
    }
    private void rect(Canvas c,float l,float t,float r,float b,int color){paint.setColor(color);paint.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,paint);}
    private void outline(Canvas c,float l,float t,float r,float b,int color,float width){paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);c.drawRect(l,t,r,b,paint);paint.setStyle(Paint.Style.FILL);}
    private void label(Canvas c,String s,float x,float y,float size,int color,boolean bold,boolean center){paint.setColor(color);paint.setTextSize(size);paint.setFakeBoldText(bold);paint.setTextAlign(center?Paint.Align.CENTER:Paint.Align.LEFT);c.drawText(s,x,y,paint);paint.setTextAlign(Paint.Align.LEFT);}
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=x;downY=y;touchStartX=x;touchStartY=y;moved=false;return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE){if(panel==0&&downY>70&&downY<getHeight()-65){float dx=x-downX,dy=y-downY;if(Math.abs(x-touchStartX)>6||Math.abs(y-touchStartY)>6)moved=true;if(moved){camX+=dx;camY+=dy;invalidate();}downX=x;downY=y;}return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_UP){
            if(moved){save();return true;}
            if(intro){intro=false;invalidate();return true;}
            if(y>=68&&y<=98&&x>=getWidth()-150){panel=4;invalidate();return true;}
            if(y>=getHeight()-60){int tab=Math.max(0,Math.min(3,(int)((x-14)/((getWidth()-36)/4f))));panel=tab;selectedPlot=-1;invalidate();return true;}
            if(panel!=0){panelTap(x,y);invalidate();save();return true;}
            gardenTap(x,y);invalidate();save();return true;
        }return true;
    }
    private void panelTap(float x,float y){
        float left=panelX(),top=panelY(),w=panelW();
        if(x>left+w-48&&y<top+48){panel=0;return;}
        if(panel==1||panel==3){float rowH=Math.min(47f,(panelH()-78f)/4f),rowStep=rowH+5f;int i=(int)((y-(top+54))/rowStep);if(i<0||i>=TYPES)return;float rowTop=top+54+i*rowStep;if(y>rowTop+rowH)return;if(panel==1&&x>left+w-112){if(coins>=COST[i]){coins-=COST[i];seeds[i]++;}}else if(panel==3){selected=i;panel=0;}}
        else if(panel==2&&y>top+150&&y<top+215){sellAll();}
        else if(panel==4&&plotCount<MAX_PLOTS&&y>top+185&&y<top+250){int price=150+((plotCount-START_PLOTS)/6)*125;if(coins>=price){coins-=price;plotCount=Math.min(MAX_PLOTS,plotCount+6);camY-=18;}}
    }
    private void sellAll(){for(int i=0;i<plotCount;i++)if(crop[i]>=0&&System.currentTimeMillis()-planted[i]>=GROW[crop[i]]){coins+=VALUE[crop[i]];crop[i]=-1;planted[i]=0;}}
    private void gardenTap(float x,float y){
        float cw=Math.min(118f,(getWidth()-90f)/COLS),ch=Math.min(78f,Math.max(62f,(getHeight()-145f)/3f));
        float left=(getWidth()-COLS*cw)/2f+camX,top=78+camY;
        int col=(int)((x-left)/cw),row=(int)((y-top)/ch);if(col<0||col>=COLS||row<0)return;
        int i=row*COLS+col;if(i>=plotCount)return;selectedPlot=i;
        if(crop[i]<0){if(seeds[selected]>0){seeds[selected]--;crop[i]=selected;planted[i]=System.currentTimeMillis();}}
        else if(System.currentTimeMillis()-planted[i]>=GROW[crop[i]]){coins+=VALUE[crop[i]];crop[i]=-1;planted[i]=0;}
    }

}
