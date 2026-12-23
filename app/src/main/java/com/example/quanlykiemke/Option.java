package com.example.quanlykiemke;

/** Một lựa chọn (id + tên) dùng cho Spinner danh mục / kho. */
public class Option {
    public final int id;
    public final String name;

    public Option(int id, String name) {
        this.id = id;
        this.name = name;
    }

    @Override
    public String toString() {
        return name;
    }
}
