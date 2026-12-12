package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public final class EasySQL {
    private Context context;
    private String databaseName;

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
            System.out.println("Failed to create database.");
        }
        return null;
    }

    public EasySQL(Context context, String databaseName){
        this.context = context;
        this.databaseName = databaseName;
    }

    public boolean doesTableExist(String tableName){
        try {
            SQLiteDatabase db = database();
            String query = "SELECT 1 FROM";
            query += ConstantStrings.space + tableName;
            Cursor cursor = db.rawQuery(query, null);
            cursor.close();
            db.close();
            return true;
        } catch (Exception exception){
            System.out.println("Failed to check if table exists.");
        }
        return false;
    }

    public String createTable(EasySQLTable table){
        try {
            SQLiteDatabase db = database();
            String query = "CREATE TABLE IF NOT EXISTS";
            query += ConstantStrings.space + table.getName();
            query += ConstantStrings.space + table.getColumnsFormattedForQuery();

            if (!doesTableExist(table.getName())){
                db.execSQL(query);
            }
            db.close();
            return "Table" + ConstantStrings.space + table.getName() + ConstantStrings.space + "created succesfully.";
        } catch (Exception exception){
            return "Failed to create table with name:" + ConstantStrings.space + table.getName();
        }
    }
}