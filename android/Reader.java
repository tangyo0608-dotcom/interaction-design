package tw.fazicreek.reader;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowInsets;
import android.webkit.*;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.io.*;

public final class Reader extends Activity {
    static final String HOST="appassets.androidplatform.net";
    static final int CAMERA=31,PICK=32;
    WebView web;
    PermissionRequest pending;
    ValueCallback<Uri[]> picking;

    static boolean trusted(Uri uri) {
        return "https".equals(uri.getScheme()) && HOST.equals(uri.getAuthority());
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xff123f3d);
        web=new WebView(this);
        root.addView(web);
        if(android.os.Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(root);
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                return !trusted(req.getUrl());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri u=req.getUrl();
                if(trusted(u)){
                    String path=u.getPath();
                    if("/app/index.html".equals(path)||"/app/story.html".equals(path)){
                        try{
                            return new WebResourceResponse("text/html","UTF-8",getAssets().open(path.substring(1)));
                        }catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","UTF-8",404,"Not Found",null,new ByteArrayInputStream(new byte[0]));
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest request){
                if(!trusted(request.getOrigin())||pending!=null||
                    !java.util.Arrays.asList(request.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)){
                    request.deny();return;
                }
                pending=request;
                if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)finishCamera(true);
                else requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA);
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest request){
                if(pending==request)pending=null;
            }
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> callback,FileChooserParams params){
                if(picking!=null)return false;
                picking=callback;
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("image/*").putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                try { startActivityForResult(pick,PICK); }
                catch(android.content.ActivityNotFoundException ex){picking=null;callback.onReceiveValue(null);}
                return true;
            }
        });
        web.loadUrl("https://"+HOST+"/app/index.html");
    }
    void finishCamera(boolean granted){
        PermissionRequest req=pending;pending=null;
        if(req==null)return;
        if(granted)req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
        else {
            req.deny();
            Toast.makeText(this,"請在設定中允許相機權限，或使用「辨識照片」。",Toast.LENGTH_LONG).show();
        }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==CAMERA)finishCamera(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED);
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=PICK||picking==null)return;
        java.util.ArrayList<Uri> list=new java.util.ArrayList<>();
        if(result==RESULT_OK&&data!=null){
            android.content.ClipData clip=data.getClipData();
            if(clip!=null)for(int i=0;i<clip.getItemCount();i++)list.add(clip.getItemAt(i).getUri());
            else list.add(data.getData());
        }
        list.removeIf(u->u==null||!"content".equals(u.getScheme())||!String.valueOf(getContentResolver().getType(u)).startsWith("image/"));
        ValueCallback<Uri[]> cb=picking;picking=null;
        cb.onReceiveValue(list.isEmpty()?null:list.toArray(new Uri[0]));
    }
    @Override public void onBackPressed(){
        web.evaluateJavascript("(()=>{for(const [a,b] of [['viewer','back'],['reader','exitBook'],['storyStage','storyHome']]){const e=document.getElementById(a);if(e&&!e.hidden){document.getElementById(b).click();return true}}return false})()",r->{if(!"true".equals(r))finish();});
    }
    @Override protected void onStop(){
        web.evaluateJavascript("document.querySelectorAll('iframe').forEach(f=>f.contentDocument?.querySelectorAll('audio,video').forEach(a=>a.pause()));if(document.querySelector('#viewer:not([hidden])'))document.getElementById('back').click()",null);
        web.onPause();super.onStop();
    }
    @Override protected void onResume(){super.onResume();web.onResume();}
    @Override protected void onDestroy(){
        if(picking!=null)picking.onReceiveValue(null);
        if(pending!=null)pending.deny();
        ((FrameLayout)web.getParent()).removeView(web);
        web.destroy();super.onDestroy();
    }
}
