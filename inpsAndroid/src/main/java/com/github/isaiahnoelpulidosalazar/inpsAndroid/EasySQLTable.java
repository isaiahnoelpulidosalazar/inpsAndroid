package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import java.util.HashMap;
import java.util.Map;

public final class EasySQLTable {
    public static final String NULL = "NULL";
    public static final String INTEGER = "INTEGER";
    public static final String REAL = "REAL";
    public static final String TEXT = "TEXT";
    public static final String BLOB = "BLOB";

    private String name;
    private Map<String, String> columnTypePair = new HashMap<>();

    public EasySQLTable(String name){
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
        query += ")";
        return query;
    }
}