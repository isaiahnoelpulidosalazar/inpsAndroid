package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.HashMap;
import java.util.Map;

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

    public String createTable(Table table){
        try {
            SQLiteDatabase db = database();
            String query = "CREATE TABLE IF NOT EXISTS";
            query += ConstantStrings.space + table.getName();
            query += ConstantStrings.space + table.getColumnsFormattedForQuery();

            if (!doesTableExist(table.getName())){
                db.execSQL(query);
            }
            db.close();
            return "Table" + ConstantStrings.space + table.getName() + ConstantStrings.space + "created successfully.";
        } catch (Exception exception){
            return "Failed to create table with name:" + ConstantStrings.space + table.getName();
        }
    }

    public String insertToTable(InsertBuilder insertBuilder){
        try {
            SQLiteDatabase db = database();
            String query = "INSERT INTO";
            query += ConstantStrings.space + insertBuilder.getTableName();
            query += ConstantStrings.space + insertBuilder.getValuesFormattedForQuery();

            if (doesTableExist(insertBuilder.getTableName())){
                db.execSQL(query);
            }
            db.close();
            return "Values inserted to table with name:" + ConstantStrings.space + insertBuilder.getTableName();
        } catch (Exception exception){
            return "Failed to insert values to table with name:" + ConstantStrings.space + insertBuilder.getTableName();
        }
    }

    public static final class Table {
        public static final String NULL = "NULL";
        public static final String INTEGER = "INTEGER";
        public static final String REAL = "REAL";
        public static final String TEXT = "TEXT";
        public static final String BLOB = "BLOB";

        private String name;
        private Map<String, String> columnTypePair = new HashMap<>();

        public Table(String name){
            this.name = name;
        }

        public void addColumn(String columnName, String dataType){
            columnTypePair.put(columnName, dataType);
        }

        public String getName(){
            return name;
        }

        public Map<String, String> getRawColumns(){
            return columnTypePair;
        }

        public String getColumnsFormattedForQuery(){
            String query = "(";
            for (String key : columnTypePair.keySet()){
                query += key +
                        ConstantStrings.space +
                        columnTypePair.get(key) +
                        ConstantStrings.comma +
                        ConstantStrings.space;
            }
            query = query.substring(0, query.length() - 2);
            query += ")";
            return query;
        }
    }

    public static final class SelectBuilder {
        private Table table;
    }

    public static final class InsertBuilder {
        private Table table;
        private Map<String, String> columnValuePair = new HashMap<>();

        public InsertBuilder(Table table){
            this.table = table;
        }

        public void add(String columnName, String columnValue){
            columnValuePair.put(columnName, columnValue);
        }

        public String getTableName(){
            return table.getName();
        }

        public Map<String, String> getRawValues(){
            return columnValuePair;
        }

        public String getValuesFormattedForQuery(){
            String query = "(";
            for (String key : columnValuePair.keySet()){
                query += key + ConstantStrings.comma + ConstantStrings.space;
            }
            query = query.substring(0, query.length() - 2);
            query += ") VALUES (";
            for (String key : columnValuePair.keySet()){
                if (table.getRawColumns().get(key).equals(Table.NULL)){
                    query += columnValuePair.get(key);
                } else if (table.getRawColumns().get(key).equals(Table.INTEGER)){
                    query += columnValuePair.get(key);
                } else if (table.getRawColumns().get(key).equals(Table.REAL)){
                    query += columnValuePair.get(key);
                } else if (table.getRawColumns().get(key).equals(Table.TEXT)){
                    query += ConstantStrings.singleQuote + columnValuePair.get(key) + ConstantStrings.singleQuote;
                } else if (table.getRawColumns().get(key).equals(Table.BLOB)){
                    query += ConstantStrings.blobPrefix +
                            ConstantStrings.singleQuote +
                            columnValuePair.get(key) +
                            ConstantStrings.singleQuote;
                }
                query += ConstantStrings.comma + ConstantStrings.space;
            }
            query = query.substring(0, query.length() - 2);
            query += ")";
            return query;
        }
    }
}