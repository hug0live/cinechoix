package fr.cinechoix;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;

public final class BackupDocumentProvider extends ContentProvider {
    static final Uri URI=Uri.parse("content://fr.cinechoix.debug.test.backup/backup.json");
    static final int MODES=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;

    @Override public boolean onCreate(){return true;}

    @Override public Bundle call(String method,String argument,Bundle extras){
        requireTestApp();
        if(method.equals("open"))getContext().grantUriPermission(getCallingPackage(),URI,MODES);
        else if(method.equals("close")){
            getContext().revokeUriPermission(URI,MODES);
            file().delete();
        }else throw new UnsupportedOperationException();
        return Bundle.EMPTY;
    }

    @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        requireTestApp();
        if(!URI.equals(uri))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(),ParcelFileDescriptor.parseMode(mode));
    }

    private void requireTestApp(){
        if(!"fr.cinechoix.debug".equals(getCallingPackage()))throw new SecurityException("Réservé aux tests CinéChoix");
    }

    private File file(){return new File(getContext().getCacheDir(),"backup.json");}
    @Override public String getType(Uri uri){return "application/json";}
    @Override public Cursor query(Uri uri,String[] p,String s,String[] args,String sort){throw new UnsupportedOperationException();}
    @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    @Override public int delete(Uri uri,String s,String[] args){throw new UnsupportedOperationException();}
    @Override public int update(Uri uri,ContentValues values,String s,String[] args){throw new UnsupportedOperationException();}
}
