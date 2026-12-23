package org.hebdomad.android;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.View;
import android.media.AudioManager;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.SeekBar;
import android.widget.ListView;
import android.widget.ArrayAdapter;
import org.libsdl.app.SDLActivity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.InputDevice;
import android.os.Handler;
import android.widget.Toast;
import java.util.HashSet;
import java.util.Set;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import android.hardware.input.InputManager;
import android.content.Intent;
import android.net.Uri;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import org.json.JSONObject;

public final class GameActivity extends SDLActivity {
    private TouchControls controls;
    private boolean editingBack;
    static native void touchKey(int scan,boolean down);
    static native void clearTouch();
    static native void controllerKey(int scan,boolean down);
    static native boolean quickState(boolean load,int slot);
    static native int quickStateResult();
    private final Handler handler=new Handler();
    private final Set<Integer> padKeys=new HashSet<>(),padAxes=new HashSet<>();
    private boolean statePending;
    private static final int REQ_EXPORT_SAVE=4101,REQ_IMPORT_SAVE=4102;
    private int transferSlot=-1;
    private InputManager inputManager;
    private final InputManager.InputDeviceListener deviceListener=new InputManager.InputDeviceListener(){
        public void onInputDeviceAdded(int id){}
        public void onInputDeviceChanged(int id){releasePad();}
        public void onInputDeviceRemoved(int id){releasePad();}
    };
    static native void setFilter(int mode);
    static native void setRenderScale(int scale);
    static native void setAspect(int mode);
    static native void setLighting(int strength);
    static native void setBeginner(boolean enabled);
    static native void equipWeapon(int weapon);
    static native void setCostume(int costume);
    static native String renderInfo();
    static native int[] touchViewport();
    float touchAspectRatio(){
        switch(getPreferences(0).getInt("aspect",0)){
            case 1:return 16f/9f;
            case 2:return 4f/3f;
            case 3:return 5f/3f;
            default:return getResources().getDisplayMetrics().widthPixels/(float)Math.max(1,getResources().getDisplayMetrics().heightPixels);
        }
    }
    static int[] rasterizeText(int[] pixels,int w,int h,int scale){return NativeText.rasterize(pixels,w,h,scale);}
    static boolean writeStateSnapshot(String path,int[] pixels,int w,int h){return SaveSlots.writeSnapshot(path,pixels,w,h);}
    protected String[] getLibraries(){return new String[]{"SDL3","main"};}
    protected String[] getArguments(){return new String[]{getFilesDir().getAbsolutePath()};}
    protected void onCreate(Bundle state){
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        inputManager=(InputManager)getSystemService(INPUT_SERVICE);
        inputManager.registerInputDeviceListener(deviceListener,handler);
        setFilter(getPreferences(0).getInt("filter",0));
        setRenderScale(getPreferences(0).getInt("renderScale",1));
        setAspect(getPreferences(0).getInt("aspect",0));
        setLighting(getPreferences(0).getInt("lighting",60));
        setBeginner(getPreferences(0).getBoolean("beginner",false));
        setCostume(getPreferences(0).getInt("costume",0));
        if(mLayout!=null){controls=new TouchControls(this);mLayout.addView(controls,new ViewGroup.LayoutParams(-1,-1));}
    }
    void showDisplaySettings(){
        if(controls!=null)controls.releaseAll();
        final String[] options={"即时存档","即时读档","导出存档","导入存档",controls.buttonsVisible()?"隐藏虚拟按钮":"显示虚拟按钮","内部渲染分辨率","画面滤镜","画面比例","虚拟按键调节","柔光渲染强度","新手模式","武器选择（全部开放）","服装纹理选择","手柄操作说明"};
        ListView list=new ListView(this);list.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,options));
        final AlertDialog settings=new AlertDialog.Builder(this).setTitle("游戏设置").setView(list).setNegativeButton("关闭",null).create();
        list.setOnItemClickListener(new android.widget.AdapterView.OnItemClickListener(){public void onItemClick(android.widget.AdapterView<?> parent,View view,int which,long id){settings.dismiss();
            switch(which){case 0:runQuickState(false);break;case 1:runQuickState(true);break;case 2:chooseTransferSlot(true);break;case 3:chooseTransferSlot(false);break;case 4:controls.setButtonsVisible(!controls.buttonsVisible());break;case 5:showResolution();break;case 6:showFilters();break;case 7:showAspect();break;case 8:controls.setButtonsVisible(true);showTouchSettings();break;case 9:showLighting();break;case 10:showBeginner();break;case 11:showWeapons();break;case 12:showCostumes();break;default:new AlertDialog.Builder(GameActivity.this).setTitle("手柄操作").setMessage("方向键 / 左摇杆：移动、选择\nA：确认 / 交互\nB：物品 / 返回\nY：地图\nStart：设置（可恢复虚拟按钮）\nL1：即时存档 · R1：即时读档\n键盘 F5 存档，F9 读档，F10 显隐按钮").setPositiveButton("关闭",null).show();}
        }});
        settings.show();
    }
    private void chooseTransferSlot(final boolean export){
        SaveSlots.show(this,!export,new SaveSlots.Selection(){public void select(int slot){
            transferSlot=slot;
            if(export){
                File source=SaveSlots.save(GameActivity.this,slot);
                if(!source.isFile()){Toast.makeText(GameActivity.this,"该槽位尚无存档",Toast.LENGTH_SHORT).show();return;}
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("application/json");i.putExtra(Intent.EXTRA_TITLE,"7day-slot"+(slot+1)+".json");startActivityForResult(i,REQ_EXPORT_SAVE);
            }else{
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("application/json");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,REQ_IMPORT_SAVE);
            }
        }});
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){
        super.onActivityResult(requestCode,resultCode,data);
        if(resultCode!=RESULT_OK||data==null||data.getData()==null||transferSlot<0)return;
        Uri uri=data.getData();File target=SaveSlots.save(this,transferSlot);
        try{
            if(requestCode==REQ_EXPORT_SAVE){
                try(InputStream in=new FileInputStream(target);OutputStream out=getContentResolver().openOutputStream(uri)){
                    if(out==null)throw new IOException("无法写入目标文件");byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);out.flush();
                }
                Toast.makeText(this,"存档已导出",Toast.LENGTH_SHORT).show();
            }else if(requestCode==REQ_IMPORT_SAVE){
                File temp=new File(getFilesDir(),"slot"+(99+transferSlot)+".json.import");
                try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("无法读取文件");byte[] b=new byte[8192];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>8*1024*1024)throw new IOException("文件过大");out.write(b,0,n);}out.flush();out.getFD().sync();
                }
                byte[] bytes=java.nio.file.Files.readAllBytes(temp.toPath());JSONObject state=new JSONObject(new String(bytes,"UTF-8"));
                if(!state.has("day")&&!state.has("map"))throw new IOException("不是有效的游戏存档");
                if(!temp.renameTo(target))throw new IOException("无法替换存档");File snap=SaveSlots.snapshot(this,transferSlot);if(snap.exists())snap.delete();
                Toast.makeText(this,"存档已导入到槽位 "+(transferSlot+1),Toast.LENGTH_SHORT).show();
            }
        }catch(Exception e){Toast.makeText(this,"存档传输失败："+e.getMessage(),Toast.LENGTH_LONG).show();}
        finally{transferSlot=-1;}
    }
    private void showLighting(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,0);
        final TextView label=new TextView(this);box.addView(label);
        SeekBar strength=new SeekBar(this);strength.setMax(100);
        int value=getPreferences(0).getInt("lighting",60);strength.setProgress(value);
        label.setText("柔光与光晕："+value+"%（0% 关闭特效）");box.addView(strength);
        strength.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int v,boolean user){if(user){setLighting(v);getPreferences(0).edit().putInt("lighting",v).apply();label.setText("柔光与光晕："+v+"%（0% 关闭特效）");}}
            public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}
        });
        new AlertDialog.Builder(this).setTitle("柔光渲染强度").setView(box).setPositiveButton("完成",null).show();
    }
    private void showBeginner(){
        new AlertDialog.Builder(this).setTitle("新手模式").setSingleChoiceItems(new String[]{"普通模式","新手模式（免受战斗伤害）"},getPreferences(0).getBoolean("beginner",false)?1:0,new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){boolean enabled=which==1;getPreferences(0).edit().putBoolean("beginner",enabled).apply();setBeginner(enabled);dialog.dismiss();}
        }).setNegativeButton("关闭",null).show();
    }
    private void showWeapons(){
        new AlertDialog.Builder(this).setTitle("武器选择（成人角色）").setItems(new String[]{"空手","小刀","西洋剑","手枪","沙鹰","黄金沙鹰（实验）"},new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){equipWeapon(which);Toast.makeText(GameActivity.this,"成人角色进入场景后装备",Toast.LENGTH_SHORT).show();}
        }).setNegativeButton("关闭",null).show();
    }
    private void showCostumes(){
        final String[] names={"普通服装","黑色服装","白色面具服装","普通服装（B 款）","黑色服装（B 款）","白色面具服装（B 款）","邪恶 Ken","邪恶 Ken（黑白）"};
        new AlertDialog.Builder(this).setTitle("服装与隐藏外观（成人角色）").setSingleChoiceItems(names,getPreferences(0).getInt("costume",0),new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){getPreferences(0).edit().putInt("costume",which).apply();setCostume(which);dialog.dismiss();Toast.makeText(GameActivity.this,"成人角色进入场景后应用外观",Toast.LENGTH_SHORT).show();}
        }).setNegativeButton("关闭",null).show();
    }
    private void showTouchSettings(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);int pad=(int)(24*getResources().getDisplayMetrics().density);box.setPadding(pad,0,pad,0);
        final TextView alphaText=new TextView(this);alphaText.setText("不透明度："+(int)(controls.controlOpacity()*100)+"%");box.addView(alphaText);
        SeekBar alpha=new SeekBar(this);alpha.setMax(90);alpha.setProgress((int)(controls.controlOpacity()*100)-10);box.addView(alpha);
        alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){if(user){controls.setControlOpacity((v+10)/100f);alphaText.setText("不透明度："+(v+10)+"%");}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        final TextView overallText=new TextView(this);overallText.setText("整体大小："+(int)(controls.controlSize()*100)+"%");box.addView(overallText);
        SeekBar overall=new SeekBar(this);overall.setMax(110);overall.setProgress((int)(controls.controlSize()*100)-50);box.addView(overall);
        overall.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){if(user){int percent=v+50;controls.setControlSize(percent/100f);overallText.setText("整体大小："+percent+"%");}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        new AlertDialog.Builder(this).setTitle("虚拟按键调节").setView(box).setPositiveButton("拖动位置",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){controls.editPositions();}}).setNeutralButton("分别调节大小",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){showElementSizePicker();}}).setNegativeButton("完成",null).show();
    }
    private void showElementSizePicker(){
        final int[] elements={-1,13,14,16,41};
        final String[] names={"摇杆","A 键","B 键","地图键","菜单键"};
        new AlertDialog.Builder(this).setTitle("选择要调整的控件").setItems(names,new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,int which){showElementSize(elements[which],names[which]);}}).setNeutralButton("恢复默认",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){controls.resetLayout();}}).setNegativeButton("返回",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){showTouchSettings();}}).show();
    }
    private void showElementSize(final int element,String name){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);int pad=(int)(24*getResources().getDisplayMetrics().density);box.setPadding(pad,pad,pad,0);
        final TextView label=new TextView(this);box.addView(label);SeekBar size=new SeekBar(this);size.setMax(110);size.setProgress((int)(controls.elementSize(element)*100)-50);box.addView(size);
        label.setText(name+"大小："+(int)(controls.elementSize(element)*100)+"%");
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){if(user){int percent=v+50;controls.setElementSize(element,percent/100f);label.setText(name+"大小："+percent+"%");}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        new AlertDialog.Builder(this).setTitle("控件大小").setView(box).setPositiveButton("完成",null).setNeutralButton("其他控件",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){showElementSizePicker();}}).show();
    }
    private void showResolution(){
        new AlertDialog.Builder(this).setTitle("内部渲染："+renderInfo()).setSingleChoiceItems(new String[]{"1× 屏幕原生分辨率","2× 超采样（立即生效）"},getPreferences(0).getInt("renderScale",1)-1,new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){getPreferences(0).edit().putInt("renderScale",which+1).apply();setRenderScale(which+1);dialog.dismiss();}
        }).setNegativeButton("关闭",null).show();
    }
    private void showAspect(){
        new AlertDialog.Builder(this).setTitle("画面比例").setSingleChoiceItems(new String[]{"自动适配横屏","16:9","4:3（游戏原始视野）","5:3"},getPreferences(0).getInt("aspect",0),new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){getPreferences(0).edit().putInt("aspect",which).apply();setAspect(which);dialog.dismiss();}
        }).setNegativeButton("关闭",null).show();
    }
    private void showFilters(){
        new AlertDialog.Builder(this).setTitle("画面滤镜").setSingleChoiceItems(new String[]{"原始画面","4xBR 边缘平滑","HQ4x 边缘平滑","Dot 点阵","扫描线","全局高清（超采样与抗锯齿）"},getPreferences(0).getInt("filter",0),new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){setFilter(which);getPreferences(0).edit().putInt("filter",which).apply();dialog.dismiss();}
        }).setNegativeButton("关闭",null).show();
    }
    private void runQuickState(boolean load){
        final boolean loading=load;
        SaveSlots.show(this,load,new SaveSlots.Selection(){
            public void select(int slot){
                File save=new File(getFilesDir(),"slot"+(99+slot)+".json");
                if(loading&&!save.isFile()){Toast.makeText(GameActivity.this,"该槽位尚无存档",Toast.LENGTH_SHORT).show();return;}
                if(!loading&&save.isFile()){
                    final int selected=slot;
                    new AlertDialog.Builder(GameActivity.this).setTitle("覆盖槽位 "+(slot+1)+"？").setMessage("将用当前游戏进度替换此槽位的存档。").setPositiveButton("覆盖",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){runQuickState(false,selected);}}).setNegativeButton("取消",null).show();
                }else runQuickState(loading,slot);
            }
        });
    }
    private void runQuickState(boolean load,final int slot){
        if(statePending)return;
        releasePad();if(controls!=null)controls.releaseAll();
        if(!quickState(load,slot)){Toast.makeText(this,"存读档正在进行",Toast.LENGTH_SHORT).show();return;}
        statePending=true;
        final boolean loading=load;
        handler.postDelayed(new Runnable(){public void run(){
            if(isFinishing()){statePending=false;return;}
            int r=quickStateResult();if(r==0){handler.postDelayed(this,100);return;}
            statePending=false;
            Toast.makeText(GameActivity.this,r==1?("槽位 "+(slot+1)+(loading?" 读档完成":" 存档及快照已保存")):r==2?"进度已保存，快照生成失败":r==-1?"请先进入游戏再存档":r==-3?"该槽位尚无存档":r==-4?"场景正在加载，请稍后再试":"存读档失败",Toast.LENGTH_LONG).show();
        }},100);
    }
    private void updatePad(Set<Integer> source,Set<Integer> next){
        Set<Integer> previous=new HashSet<>(padKeys);previous.addAll(padAxes);source.clear();source.addAll(next);
        Set<Integer> current=new HashSet<>(padKeys);current.addAll(padAxes);
        for(int scan:previous)if(!current.contains(scan))controllerKey(scan,false);
        for(int scan:current)if(!previous.contains(scan))controllerKey(scan,true);
    }
    private int controllerScan(int key){
        switch(key){
            case KeyEvent.KEYCODE_DPAD_UP:return 26;
            case KeyEvent.KEYCODE_DPAD_DOWN:return 22;
            case KeyEvent.KEYCODE_DPAD_LEFT:return 4;
            case KeyEvent.KEYCODE_DPAD_RIGHT:return 7;
            case KeyEvent.KEYCODE_BUTTON_A:return 13;
            case KeyEvent.KEYCODE_BUTTON_B:return 14;
            case KeyEvent.KEYCODE_BUTTON_X:return 15;
            case KeyEvent.KEYCODE_BUTTON_Y:return 16;
            case KeyEvent.KEYCODE_BUTTON_SELECT:return 41;
            default:return 0;
        }
    }
    private boolean handleControllerKey(KeyEvent event){
        int key=event.getKeyCode();
        boolean common=key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT||KeyEvent.isGamepadButton(key);
        boolean source=(event.getSource()&(InputDevice.SOURCE_GAMEPAD|InputDevice.SOURCE_JOYSTICK|InputDevice.SOURCE_DPAD))!=0;
        if(!common&&!source)return false;
        boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(down&&controls!=null)controls.setButtonsVisibleFromController(false);
        int scan=controllerScan(key);
        if(scan!=0){
            Set<Integer> next=new HashSet<>(padKeys);
            if(down)next.add(scan);else next.remove(scan);
            updatePad(padKeys,next);return true;
        }
        if(key==KeyEvent.KEYCODE_BUTTON_START||key==KeyEvent.KEYCODE_BUTTON_MODE||key==KeyEvent.KEYCODE_BUTTON_L1||key==KeyEvent.KEYCODE_BUTTON_R1){
            if(down&&event.getRepeatCount()==0){
                if(key==KeyEvent.KEYCODE_BUTTON_L1)runQuickState(false);
                else if(key==KeyEvent.KEYCODE_BUTTON_R1)runQuickState(true);
                else showDisplaySettings();
            }
            return true;
        }
        return true;
    }
    // Some Android Bluetooth HID implementations bypass dispatchKeyEvent and
    // deliver directly through these callbacks, especially after the overlay
    // is hidden. Keep both paths on the same controller state machine.
    @Override public boolean onKeyDown(int keyCode,KeyEvent event){
        if(handleControllerKey(event))return true;
        return super.onKeyDown(keyCode,event);
    }
    @Override public boolean onKeyUp(int keyCode,KeyEvent event){
        if(handleControllerKey(event))return true;
        return super.onKeyUp(keyCode,event);
    }
    private void releasePad(){for(int scan:padKeys)controllerKey(scan,false);for(int scan:padAxes)controllerKey(scan,false);padKeys.clear();padAxes.clear();}
    private float axis(MotionEvent e,int axis){InputDevice device=e.getDevice();InputDevice.MotionRange range=device==null?null:device.getMotionRange(axis,e.getSource());float v=e.getAxisValue(axis);return Math.abs(v)>Math.max(.20f,range==null?0:range.getFlat())?v:0;}
    public boolean dispatchGenericMotionEvent(MotionEvent e){
        int source=e.getSource();
        if((source&(InputDevice.SOURCE_JOYSTICK|InputDevice.SOURCE_GAMEPAD|InputDevice.SOURCE_DPAD))!=0&&e.getActionMasked()==MotionEvent.ACTION_MOVE){
            float x=axis(e,MotionEvent.AXIS_X),y=axis(e,MotionEvent.AXIS_Y);
            if(Math.abs(x)<.01f)x=axis(e,MotionEvent.AXIS_Z);
            if(Math.abs(y)<.01f)y=axis(e,MotionEvent.AXIS_RZ);
            float hx=axis(e,MotionEvent.AXIS_HAT_X),hy=axis(e,MotionEvent.AXIS_HAT_Y);
            if(controls!=null&&(Math.abs(x)>.3f||Math.abs(y)>.3f||Math.abs(hx)>.3f||Math.abs(hy)>.3f))controls.setButtonsVisibleFromController(false);
            Set<Integer> next=new HashSet<>();if(x<-.3f||hx<0)next.add(4);if(x>.3f||hx>0)next.add(7);if(y<-.3f||hy<0)next.add(26);if(y>.3f||hy>0)next.add(22);updatePad(padAxes,next);return true;
        }return super.dispatchGenericMotionEvent(e);
    }
    public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus){releasePad();if(controls!=null)controls.releaseAll();}}
    protected void onPause(){releasePad();if(controls!=null)controls.releaseAll();super.onPause();}
    protected void onDestroy(){if(inputManager!=null)inputManager.unregisterInputDeviceListener(deviceListener);handler.removeCallbacksAndMessages(null);super.onDestroy();}
    public boolean dispatchKeyEvent(android.view.KeyEvent event){
        int key=event.getKeyCode();boolean down=event.getAction()==KeyEvent.ACTION_DOWN;
        if(key==KeyEvent.KEYCODE_F5||key==KeyEvent.KEYCODE_F9||key==KeyEvent.KEYCODE_F10){if(down&&event.getRepeatCount()==0){if(key==KeyEvent.KEYCODE_F10)controls.setButtonsVisible(!controls.buttonsVisible());else runQuickState(key==KeyEvent.KEYCODE_F9);}return true;}
        if(handleControllerKey(event))return true;
        if(event.getKeyCode()==android.view.KeyEvent.KEYCODE_BACK){
            if(event.getAction()==android.view.KeyEvent.ACTION_DOWN&&controls!=null&&controls.finishEditing())editingBack=true;
            if(editingBack){if(event.getAction()==android.view.KeyEvent.ACTION_UP)editingBack=false;return true;}
        }
        return super.dispatchKeyEvent(event);
    }
}
