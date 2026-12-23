package com.example.quanlykiemke;

/** Thông tin một mặt hàng. */
public class Product {
    public int id;
    public String code = "";
    public String name = "";
    public int categoryId;      // 0 = chưa phân loại
    public int warehouseId;     // 0 = chưa chọn kho
    public int quantity;
    public double price;
    public String image;        // đường dẫn ảnh trong bộ nhớ app, có thể null
    public String unit = "Cái";
    public int minStock = 5;    // cảnh báo sắp hết khi quantity <= minStock
    public int maxStock = 0;    // 0 = không giới hạn; > 0: cảnh báo tồn quá nhiều
    public String categoryName = "";
    public String warehouseName = "";

    public boolean isLow() {
        return quantity <= minStock;
    }

    public boolean isOver() {
        return maxStock > 0 && quantity > maxStock;
    }
}
