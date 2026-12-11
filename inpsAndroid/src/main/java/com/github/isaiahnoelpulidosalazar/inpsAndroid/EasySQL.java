package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.widget.Toast;

public final class EasySQL {
    Context context;
    String databaseName;

    SQLiteDatabase database(){
        try {
            SQLiteOpenHelper openHelper = new SQLiteOpenHelper(context, databaseName, null, 1){
                @Override
                public void onCreate(SQLiteDatabase db) { }
                @Override
                public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) { }
            };
            return openHelper.getReadableDatabase();
        } catch (Exception exception){
            Toast.makeText(context, "Failed to create database.", Toast.LENGTH_LONG).show();
        }
        return null;
    }

    public EasySQL(Context context, String databaseName){
        this.context = context;
        this.databaseName = databaseName;
    }

    public void createTable(EasySQLTable table){
        try {
            SQLiteDatabase db = database();
        } catch (Exception exception){
            Toast.makeText(context, "Failed to create table.", Toast.LENGTH_LONG).show();
        }
    }
}