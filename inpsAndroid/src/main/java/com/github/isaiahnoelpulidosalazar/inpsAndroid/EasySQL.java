package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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
            String query = "SELECT 1 FROM " + tableName;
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
            String query = "CREATE TABLE IF NOT EXISTS " + table.getName() + " " + table.getColumnsFormattedForQuery();
            if (!doesTableExist(table.getName())){
                db.execSQL(query);
            }
            db.close();
            return "Table " + table.getName() + " created successfully.";
        } catch (Exception exception){
            return "Failed to create table with name: " + table.getName();
        }
    }

    public String insertToTable(InsertBuilder insertBuilder){
        try {
            SQLiteDatabase db = database();
            String query = "INSERT INTO " + insertBuilder.getTableName() + " " + insertBuilder.getValuesFormattedForQuery();
            if (doesTableExist(insertBuilder.getTableName())){
                db.execSQL(query);
            }
            db.close();
            return "Values inserted to table with name: " + insertBuilder.getTableName();
        } catch (Exception exception){
            return "Failed to insert values to table with name: " + insertBuilder.getTableName();
        }
    }

    public String deleteTable(String tableName){
        try {
            SQLiteDatabase db = database();
            String query = "DROP TABLE " + tableName;
            if (doesTableExist(tableName)){
                db.execSQL(query);
            }
            db.close();
            return "Table " + tableName + " deleted successfully.";
        } catch (Exception exception){
            return "Failed to delete table with name: " + tableName;
        }
    }

    public String clearTable(String tableName){
        try {
            SQLiteDatabase db = database();
            String query = "DELETE FROM " + tableName;
            if (doesTableExist(tableName)){
                db.execSQL(query);
            }
            db.close();
            return "Table " + tableName + " deleted successfully.";
        } catch (Exception exception){
            return "Failed to delete table with name: " + tableName;
        }
    }

    public List<Map<String, String>> getRawTableValues(String tableName){
        List<Map<String, String>> tableRows = new ArrayList<>();
        try {
            SQLiteDatabase db = database();
            String query = "SELECT * FROM " + tableName;
            Cursor cursor = db.rawQuery(query, null);
            String[] columns = cursor.getColumnNames();
            while (cursor.moveToNext()){
                Map<String, String> columnRowPair = new LinkedHashMap<>();
                for (int a = 0; a < columns.length; a++){
                    int columnType = cursor.getType(a);
                    if (columnType == Cursor.FIELD_TYPE_NULL){
                        columnRowPair.put(columns[a], null);
                    } else if (columnType == Cursor.FIELD_TYPE_BLOB){
                        StringBuilder blobToString = new StringBuilder();
                        for (byte b : cursor.getBlob(a)){
                            blobToString.append(String.format("%02X", b));
                        }
                        columnRowPair.put(columns[a], blobToString.toString());
                    } else {
                        columnRowPair.put(columns[a], cursor.getString(a));
                    }
                }
                tableRows.add(columnRowPair);
            }
            cursor.close();
            db.close();
        } catch (Exception exception){
            System.out.println("Failed to read table with name: " + tableName);
        }
        return tableRows;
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
                query += key + " " + columnTypePair.get(key) + ", ";
            }
            query = query.substring(0, query.length() - 2);
            query += ")";
            return query;
        }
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

        public String getValuesFormattedForQuery(){
            String query = "(";
            for (String key : columnValuePair.keySet()){
                query += key + ", ";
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
                    query += "'" + columnValuePair.get(key) + "'";
                } else if (table.getRawColumns().get(key).equals(Table.BLOB)){
                    query += "X'" + columnValuePair.get(key) + "'";
                }
                query += ", ";
            }
            query = query.substring(0, query.length() - 2);
            query += ")";
            return query;
        }
    }
}