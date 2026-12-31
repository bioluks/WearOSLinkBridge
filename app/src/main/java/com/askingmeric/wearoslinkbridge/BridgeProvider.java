package com.askingmeric.wearoslinkbridge;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

public final class BridgeProvider extends ContentProvider {
    @Override public boolean onCreate(){return true;}
    static boolean callerAllowed(android.content.Context context) {
        int uid=Binder.getCallingUid();
        if(uid==Process.myUid())return true;
        String[] packages=context.getPackageManager().getPackagesForUid(uid);
        if(packages!=null)for(String name:packages)if(name.equals("com.google.android.gms")||name.equals(Policy.PACKAGE))return true;
        return false;
    }
    @Override public Bundle call(String method,String arg,Bundle extras) {
        if("provision".equals(method)){
            int uid=Binder.getCallingUid();
            if(uid!=2000&&uid!=0)throw new SecurityException("ADB shell authorization required");
            BridgeService service=BridgeService.current;
            if(service==null)throw new IllegalStateException("Start Vector target mode first");
            return service.provision();
        }
        if(!callerAllowed(getContext()))throw new SecurityException("Untrusted caller");
        if(!"endpoint".equals(method))throw new IllegalArgumentException("Unknown operation");
        BridgeService service=BridgeService.current;
        return service==null?new Bundle():service.endpoint();
    }
    @Override public Cursor query(Uri u,String[]p,String s,String[]a,String o){throw new UnsupportedOperationException();}
    @Override public String getType(Uri u){return null;}
    @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    @Override public int delete(Uri u,String s,String[]a){throw new UnsupportedOperationException();}
    @Override public int update(Uri u,ContentValues v,String s,String[]a){throw new UnsupportedOperationException();}
}
