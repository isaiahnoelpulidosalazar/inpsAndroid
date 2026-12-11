package com.github.isaiahnoelpulidosalazar.inpsAndroid;

import java.util.HashMap;
import java.util.Map;

public final class EasySQLTable {
    static final String NULL = "NULL";
    static final String INTEGER = "INTEGER";
    static final String REAL = "REAL";
    static final String TEXT = "TEXT";
    static final String BLOB = "BLOB";

    String name;
    Map<String, String> columnTypePair = new HashMap<>();

    public EasySQLTable(String name){
        this.name = name;
    }

    public void addColumn(String columnName, String dataType){
        columnTypePair.put(columnName, dataType);
    }

    public String getName(){
        return name;
    }

    public Map<String, String> getColumns(){
        return columnTypePair;
    }
}
