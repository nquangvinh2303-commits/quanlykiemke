package com.example.quanlykiemke;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "QuanLyKiemKe.db";
    public static final int DATABASE_VERSION = 2;

    private static DatabaseHelper instance;

    /** Dùng chung một kết nối cho toàn bộ app. */
    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }

    /** Đóng kết nối (dùng trước khi khôi phục file dữ liệu). */
    public static synchronized void closeInstance() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    private DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    public static String now() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                Locale.US).format(new Date());
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    // =====================================================================
    // TẠO / NÂNG CẤP CSDL
    // =====================================================================

    @Override
    public void onCreate(SQLiteDatabase db) {

        db.execSQL("CREATE TABLE Users (" +
                "UserID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "Username TEXT NOT NULL UNIQUE," +
                "Password TEXT NOT NULL," +
                "FullName TEXT," +
                "Role TEXT NOT NULL DEFAULT 'staff')");

        db.execSQL("CREATE TABLE Categories (" +
                "CategoryID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "CategoryName TEXT NOT NULL," +
                "Description TEXT)");

        db.execSQL("CREATE TABLE Warehouses (" +
                "WarehouseID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "WarehouseName TEXT NOT NULL," +
                "Address TEXT)");

        db.execSQL("CREATE TABLE Products (" +
                "ProductID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ProductCode TEXT NOT NULL UNIQUE," +
                "ProductName TEXT NOT NULL," +
                "CategoryID INTEGER," +
                "WarehouseID INTEGER," +
                "Quantity INTEGER NOT NULL DEFAULT 0 CHECK(Quantity >= 0)," +
                "UnitPrice REAL NOT NULL DEFAULT 0," +
                "Image TEXT," +
                "CreatedAt TEXT DEFAULT CURRENT_TIMESTAMP," +
                "Unit TEXT DEFAULT 'Cái'," +
                "MinStock INTEGER NOT NULL DEFAULT 5," +
                "MaxStock INTEGER NOT NULL DEFAULT 0," +
                "IsActive INTEGER NOT NULL DEFAULT 1," +
                "FOREIGN KEY(CategoryID) REFERENCES Categories(CategoryID)," +
                "FOREIGN KEY(WarehouseID) REFERENCES Warehouses(WarehouseID))");

        db.execSQL("CREATE TABLE ImportReceipts (" +
                "ImportID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ImportDate TEXT DEFAULT CURRENT_TIMESTAMP," +
                "UserID INTEGER," +
                "TotalAmount REAL DEFAULT 0," +
                "Note TEXT," +
                "FOREIGN KEY(UserID) REFERENCES Users(UserID))");

        db.execSQL("CREATE TABLE ImportDetails (" +
                "ImportDetailID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ImportID INTEGER NOT NULL," +
                "ProductID INTEGER NOT NULL," +
                "Quantity INTEGER NOT NULL CHECK(Quantity > 0)," +
                "Price REAL NOT NULL CHECK(Price >= 0)," +
                "FOREIGN KEY(ImportID) REFERENCES ImportReceipts(ImportID)," +
                "FOREIGN KEY(ProductID) REFERENCES Products(ProductID))");

        db.execSQL("CREATE TABLE ExportReceipts (" +
                "ExportID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ExportDate TEXT DEFAULT CURRENT_TIMESTAMP," +
                "UserID INTEGER," +
                "TotalAmount REAL DEFAULT 0," +
                "Note TEXT," +
                "FOREIGN KEY(UserID) REFERENCES Users(UserID))");

        db.execSQL("CREATE TABLE ExportDetails (" +
                "ExportDetailID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "ExportID INTEGER NOT NULL," +
                "ProductID INTEGER NOT NULL," +
                "Quantity INTEGER NOT NULL CHECK(Quantity > 0)," +
                "Price REAL NOT NULL CHECK(Price >= 0)," +
                "FOREIGN KEY(ExportID) REFERENCES ExportReceipts(ExportID)," +
                "FOREIGN KEY(ProductID) REFERENCES Products(ProductID))");

        db.execSQL("CREATE TABLE InventoryChecks (" +
                "CheckID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "CheckDate TEXT DEFAULT CURRENT_TIMESTAMP," +
                "UserID INTEGER," +
                "Note TEXT," +
                "Adjusted INTEGER NOT NULL DEFAULT 0," +
                "FOREIGN KEY(UserID) REFERENCES Users(UserID))");

        db.execSQL("CREATE TABLE InventoryDetails (" +
                "DetailID INTEGER PRIMARY KEY AUTOINCREMENT," +
                "CheckID INTEGER NOT NULL," +
                "ProductID INTEGER NOT NULL," +
                "SystemQuantity INTEGER NOT NULL," +
                "ActualQuantity INTEGER NOT NULL," +
                "Difference INTEGER NOT NULL," +
                "Note TEXT," +
                "FOREIGN KEY(CheckID) REFERENCES InventoryChecks(CheckID)," +
                "FOREIGN KEY(ProductID) REFERENCES Products(ProductID))");

        createIndexes(db);
        insertSampleData(db);
    }

    private void createIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_inv_detail_check " +
                "ON InventoryDetails(CheckID)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_inv_detail_product " +
                "ON InventoryDetails(ProductID)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_wh " +
                "ON Products(WarehouseID)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_cat " +
                "ON Products(CategoryID)");
    }

    private void insertSampleData(SQLiteDatabase db) {

        ContentValues admin = new ContentValues();
        admin.put("Username", "admin");
        admin.put("Password", PasswordUtil.hash("123456"));
        admin.put("FullName", "Quản trị viên");
        admin.put("Role", "admin");
        db.insert("Users", null, admin);

        db.execSQL("INSERT INTO Categories(CategoryName) VALUES('Điện tử')");
        db.execSQL("INSERT INTO Categories(CategoryName) VALUES('Điện thoại')");
        db.execSQL("INSERT INTO Categories(CategoryName) VALUES('Phụ kiện')");

        db.execSQL("INSERT INTO Warehouses(WarehouseName,Address) " +
                "VALUES('Kho Chính','Khu vực A')");
        db.execSQL("INSERT INTO Warehouses(WarehouseName,Address) " +
                "VALUES('Kho Phụ','Khu vực B')");

        db.execSQL("INSERT INTO Products(ProductCode,ProductName,CategoryID,WarehouseID,Quantity,UnitPrice) " +
                "VALUES('TV-49X95L','Smart TV Sony',1,1,42,15000000)");
        db.execSQL("INSERT INTO Products(ProductCode,ProductName,CategoryID,WarehouseID,Quantity,UnitPrice) " +
                "VALUES('IP15PM-256','iPhone 15 Pro Max',2,1,18,25000000)");
        db.execSQL("INSERT INTO Products(ProductCode,ProductName,CategoryID,WarehouseID,Quantity,UnitPrice) " +
                "VALUES('WH-1000XM5','Tai nghe Sony',3,2,29,6500000)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE Products ADD COLUMN Unit TEXT DEFAULT 'Cái'");
            db.execSQL("ALTER TABLE Products ADD COLUMN MinStock INTEGER NOT NULL DEFAULT 5");
            db.execSQL("ALTER TABLE Products ADD COLUMN MaxStock INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE Products ADD COLUMN IsActive INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE Users ADD COLUMN Role TEXT NOT NULL DEFAULT 'staff'");
            db.execSQL("ALTER TABLE InventoryChecks ADD COLUMN Adjusted INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE InventoryDetails ADD COLUMN Note TEXT");

            db.execSQL("UPDATE Users SET Role='admin' WHERE Username='admin'");

            // Băm lại mật khẩu cũ đang lưu dạng thô
            Cursor c = db.rawQuery("SELECT UserID, Password FROM Users", null);
            try {
                while (c.moveToNext()) {
                    String stored = c.getString(1);
                    if (stored != null && stored.indexOf(':') < 0) {
                        ContentValues v = new ContentValues();
                        v.put("Password", PasswordUtil.hash(stored));
                        db.update("Users", v, "UserID=?",
                                new String[]{String.valueOf(c.getInt(0))});
                    }
                }
            } finally {
                c.close();
            }

            createIndexes(db);
        }
    }

    // =====================================================================
    // TÀI KHOẢN
    // =====================================================================

    /** Kiểm tra đăng nhập; thành công thì lưu vào Session. */
    public boolean authenticate(Context context, String username, String password) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT UserID, Password, FullName, Role FROM Users WHERE Username=?",
                new String[]{username});
        try {
            if (c.moveToFirst()) {
                if (PasswordUtil.verify(password, c.getString(1))) {
                    Session.login(context, c.getInt(0), username,
                            c.getString(2), c.getString(3));
                    return true;
                }
            }
            return false;
        } finally {
            c.close();
        }
    }

    public boolean changePassword(int userId, String oldPass, String newPass) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("SELECT Password FROM Users WHERE UserID=?",
                new String[]{String.valueOf(userId)});
        try {
            if (!c.moveToFirst() || !PasswordUtil.verify(oldPass, c.getString(0))) {
                return false;
            }
        } finally {
            c.close();
        }
        ContentValues v = new ContentValues();
        v.put("Password", PasswordUtil.hash(newPass));
        return db.update("Users", v, "UserID=?",
                new String[]{String.valueOf(userId)}) > 0;
    }

    public long addUser(String username, String password,
                        String fullName, String role) {
        ContentValues v = new ContentValues();
        v.put("Username", username);
        v.put("Password", PasswordUtil.hash(password));
        v.put("FullName", fullName);
        v.put("Role", role);
        return getWritableDatabase().insert("Users", null, v);
    }

    // =====================================================================
    // DANH MỤC & KHO
    // =====================================================================

    public List<Option> getCategories() {
        return getOptions("SELECT CategoryID, CategoryName FROM Categories " +
                "ORDER BY CategoryName");
    }

    public List<Option> getWarehouses() {
        return getOptions("SELECT WarehouseID, WarehouseName FROM Warehouses " +
                "ORDER BY WarehouseName");
    }

    private List<Option> getOptions(String sql) {
        List<Option> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(sql, null);
        try {
            while (c.moveToNext()) {
                list.add(new Option(c.getInt(0), c.getString(1)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Trả về danh sách {id, tên, mô tả/địa chỉ}. */
    public List<String[]> getCatalog(boolean warehouse) {
        String sql = warehouse
                ? "SELECT WarehouseID, WarehouseName, COALESCE(Address,'') " +
                "FROM Warehouses ORDER BY WarehouseName"
                : "SELECT CategoryID, CategoryName, COALESCE(Description,'') " +
                "FROM Categories ORDER BY CategoryName";
        List<String[]> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(sql, null);
        try {
            while (c.moveToNext()) {
                list.add(new String[]{
                        String.valueOf(c.getInt(0)), c.getString(1), c.getString(2)});
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long addCatalog(boolean warehouse, String name, String extra) {
        ContentValues v = new ContentValues();
        v.put(warehouse ? "WarehouseName" : "CategoryName", name);
        v.put(warehouse ? "Address" : "Description", extra);
        return getWritableDatabase().insert(
                warehouse ? "Warehouses" : "Categories", null, v);
    }

    public int updateCatalog(boolean warehouse, int id, String name, String extra) {
        ContentValues v = new ContentValues();
        v.put(warehouse ? "WarehouseName" : "CategoryName", name);
        v.put(warehouse ? "Address" : "Description", extra);
        return getWritableDatabase().update(
                warehouse ? "Warehouses" : "Categories", v,
                warehouse ? "WarehouseID=?" : "CategoryID=?",
                new String[]{String.valueOf(id)});
    }

    /** Số mặt hàng (kể cả đã ẩn) đang tham chiếu tới danh mục / kho. */
    public int countProductsUsing(boolean warehouse, int id) {
        return queryInt("SELECT COUNT(*) FROM Products WHERE " +
                        (warehouse ? "WarehouseID=?" : "CategoryID=?"),
                String.valueOf(id));
    }

    public int deleteCatalog(boolean warehouse, int id) {
        return getWritableDatabase().delete(
                warehouse ? "Warehouses" : "Categories",
                warehouse ? "WarehouseID=?" : "CategoryID=?",
                new String[]{String.valueOf(id)});
    }

    // =====================================================================
    // HÀNG HÓA
    // =====================================================================

    private static final String PRODUCT_SELECT =
            "SELECT p.ProductID, p.ProductCode, p.ProductName, " +
                    "COALESCE(p.CategoryID,0), COALESCE(p.WarehouseID,0), " +
                    "p.Quantity, p.UnitPrice, p.Image, " +
                    "COALESCE(p.Unit,'Cái'), p.MinStock, p.MaxStock, " +
                    "COALESCE(c.CategoryName,''), COALESCE(w.WarehouseName,'') " +
                    "FROM Products p " +
                    "LEFT JOIN Categories c ON p.CategoryID = c.CategoryID " +
                    "LEFT JOIN Warehouses w ON p.WarehouseID = w.WarehouseID ";

    private Product readProduct(Cursor c) {
        Product p = new Product();
        p.id = c.getInt(0);
        p.code = c.getString(1);
        p.name = c.getString(2);
        p.categoryId = c.getInt(3);
        p.warehouseId = c.getInt(4);
        p.quantity = c.getInt(5);
        p.price = c.getDouble(6);
        p.image = c.getString(7);
        p.unit = c.getString(8);
        p.minStock = c.getInt(9);
        p.maxStock = c.getInt(10);
        p.categoryName = c.getString(11);
        p.warehouseName = c.getString(12);
        return p;
    }

    /**
     * Lấy danh sách hàng đang hoạt động.
     * categoryId / warehouseId = 0 nghĩa là không lọc.
     * sort: "new" | "name" | "qty_asc" | "qty_desc".
     */
    public List<Product> queryProducts(String keyword, int categoryId,
                                       int warehouseId, String sort) {
        StringBuilder sql = new StringBuilder(PRODUCT_SELECT);
        sql.append("WHERE p.IsActive=1 ");
        List<String> args = new ArrayList<>();

        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (p.ProductCode LIKE ? OR p.ProductName LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (categoryId > 0) {
            sql.append("AND p.CategoryID=? ");
            args.add(String.valueOf(categoryId));
        }
        if (warehouseId > 0) {
            sql.append("AND p.WarehouseID=? ");
            args.add(String.valueOf(warehouseId));
        }

        if ("name".equals(sort)) {
            sql.append("ORDER BY p.ProductName COLLATE NOCASE");
        } else if ("qty_asc".equals(sort)) {
            sql.append("ORDER BY p.Quantity ASC, p.ProductName");
        } else if ("qty_desc".equals(sort)) {
            sql.append("ORDER BY p.Quantity DESC, p.ProductName");
        } else {
            sql.append("ORDER BY p.ProductID DESC");
        }

        List<Product> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                sql.toString(), args.toArray(new String[0]));
        try {
            while (c.moveToNext()) {
                list.add(readProduct(c));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public Product findProductByCode(String code) {
        Cursor c = getReadableDatabase().rawQuery(
                PRODUCT_SELECT + "WHERE p.IsActive=1 AND p.ProductCode=?",
                new String[]{code});
        try {
            return c.moveToFirst() ? readProduct(c) : null;
        } finally {
            c.close();
        }
    }

    private ContentValues productValues(Product p) {
        ContentValues v = new ContentValues();
        v.put("ProductCode", p.code);
        v.put("ProductName", p.name);
        if (p.categoryId > 0) v.put("CategoryID", p.categoryId);
        else v.putNull("CategoryID");
        if (p.warehouseId > 0) v.put("WarehouseID", p.warehouseId);
        else v.putNull("WarehouseID");
        v.put("UnitPrice", p.price);
        v.put("Unit", p.unit);
        v.put("MinStock", p.minStock);
        v.put("MaxStock", p.maxStock);
        if (p.image != null) v.put("Image", p.image);
        return v;
    }

    /**
     * Thêm hàng. Nếu mã trùng với một mặt hàng đã bị ẩn (xóa mềm) thì
     * khôi phục mặt hàng đó với thông tin mới. Trả về -1 nếu mã đã tồn tại.
     */
    public long addProduct(Product p) {
        SQLiteDatabase db = getWritableDatabase();

        Cursor c = db.rawQuery(
                "SELECT ProductID, IsActive FROM Products WHERE ProductCode=?",
                new String[]{p.code});
        try {
            if (c.moveToFirst()) {
                if (c.getInt(1) == 1) return -1;

                ContentValues v = productValues(p);
                v.put("Quantity", p.quantity);
                v.put("IsActive", 1);
                db.update("Products", v, "ProductID=?",
                        new String[]{String.valueOf(c.getInt(0))});
                return c.getInt(0);
            }
        } finally {
            c.close();
        }

        ContentValues v = productValues(p);
        v.put("Quantity", p.quantity);
        return db.insert("Products", null, v);
    }

    /** Cập nhật thông tin hàng. Số lượng tồn chỉ đổi qua nhập/xuất/kiểm kê. */
    public int updateProduct(Product p) {
        return getWritableDatabase().update("Products", productValues(p),
                "ProductID=?", new String[]{String.valueOf(p.id)});
    }

    /** Xóa mềm: giữ lại lịch sử kiểm kê, nhập, xuất. */
    public int deleteProduct(int id) {
        ContentValues v = new ContentValues();
        v.put("IsActive", 0);
        return getWritableDatabase().update("Products", v, "ProductID=?",
                new String[]{String.valueOf(id)});
    }

    // =====================================================================
    // THỐNG KÊ
    // =====================================================================

    private int queryInt(String sql, String... args) {
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public int countProducts() {
        return queryInt("SELECT COUNT(*) FROM Products WHERE IsActive=1");
    }

    public int countLowStock() {
        return queryInt("SELECT COUNT(*) FROM Products " +
                "WHERE IsActive=1 AND Quantity <= MinStock");
    }

    public int countOverStock() {
        return queryInt("SELECT COUNT(*) FROM Products " +
                "WHERE IsActive=1 AND MaxStock > 0 AND Quantity > MaxStock");
    }

    /** Các cảnh báo tồn kho (sắp hết trước, tồn nhiều sau). */
    public List<String> getStockWarnings(int limit) {
        List<String> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ProductCode, ProductName, Quantity, MinStock, MaxStock, " +
                        "CASE WHEN Quantity <= MinStock THEN 0 ELSE 1 END AS Kind " +
                        "FROM Products WHERE IsActive=1 AND " +
                        "(Quantity <= MinStock OR (MaxStock > 0 AND Quantity > MaxStock)) " +
                        "ORDER BY Kind, Quantity ASC LIMIT " + limit, null);
        try {
            while (c.moveToNext()) {
                boolean low = c.getInt(5) == 0;
                list.add(c.getString(0) + "\n" + c.getString(1) +
                        "\nTồn: " + c.getInt(2) +
                        (low ? " (sắp hết, tối thiểu " + c.getInt(3) + ")"
                                : " (vượt mức tối đa " + c.getInt(4) + ")"));
            }
        } finally {
            c.close();
        }
        return list;
    }

    public long getLatestCheckId() {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT MAX(CheckID) FROM InventoryChecks", null);
        try {
            return c.moveToFirst() ? c.getLong(0) : 0;
        } finally {
            c.close();
        }
    }

    public String getCheckDate(long checkId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT CheckDate FROM InventoryChecks WHERE CheckID=?",
                new String[]{String.valueOf(checkId)});
        try {
            return c.moveToFirst() ? c.getString(0) : "";
        } finally {
            c.close();
        }
    }

    public int countCheckItems(long checkId) {
        return queryInt("SELECT COUNT(*) FROM InventoryDetails WHERE CheckID=?",
                String.valueOf(checkId));
    }

    public int countCheckDifferences(long checkId) {
        return queryInt("SELECT COUNT(*) FROM InventoryDetails " +
                "WHERE CheckID=? AND Difference != 0", String.valueOf(checkId));
    }

    /** Tổng hợp tồn kho theo kho hoặc danh mục: {tên, số mặt hàng, số lượng, giá trị}. */
    public List<String[]> getStockSummary(boolean byWarehouse) {
        String join = byWarehouse
                ? "LEFT JOIN Warehouses g ON p.WarehouseID = g.WarehouseID"
                : "LEFT JOIN Categories g ON p.CategoryID = g.CategoryID";
        String nameCol = byWarehouse ? "g.WarehouseName" : "g.CategoryName";

        List<String[]> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COALESCE(" + nameCol + ", '(Chưa chọn)'), COUNT(*), " +
                        "SUM(p.Quantity), SUM(p.Quantity * p.UnitPrice) " +
                        "FROM Products p " + join + " WHERE p.IsActive=1 " +
                        "GROUP BY 1 ORDER BY 4 DESC", null);
        try {
            while (c.moveToNext()) {
                list.add(new String[]{
                        c.getString(0),
                        String.valueOf(c.getInt(1)),
                        String.valueOf(c.getLong(2)),
                        String.valueOf(c.getDouble(3))});
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Tổng nhập hoặc xuất trong N ngày gần đây: {số phiếu, tổng tiền}. */
    public double[] getFlowSummary(boolean isImport, int days) {
        String table = isImport ? "ImportReceipts" : "ExportReceipts";
        String dateCol = isImport ? "ImportDate" : "ExportDate";
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT COUNT(*), COALESCE(SUM(TotalAmount),0) FROM " + table +
                        " WHERE " + dateCol + " >= datetime('now','localtime','-" +
                        days + " days')", null);
        try {
            if (c.moveToFirst()) {
                return new double[]{c.getInt(0), c.getDouble(1)};
            }
        } finally {
            c.close();
        }
        return new double[]{0, 0};
    }

    // =====================================================================
    // PHIẾU NHẬP / XUẤT KHO
    // =====================================================================

    public static class Line {
        public int productId;
        public String label;
        public int qty;
        public double price;
    }

    /** Tạo phiếu nhập/xuất và cập nhật tồn kho trong một transaction. */
    public long createReceipt(boolean isImport, List<Line> lines,
                              String note, int userId) throws Exception {
        if (lines.isEmpty()) throw new Exception("Phiếu chưa có mặt hàng nào");

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            double total = 0;
            for (Line l : lines) total += l.qty * l.price;

            ContentValues head = new ContentValues();
            head.put(isImport ? "ImportDate" : "ExportDate", now());
            if (userId > 0) head.put("UserID", userId);
            head.put("TotalAmount", total);
            head.put("Note", note);

            long receiptId = db.insert(
                    isImport ? "ImportReceipts" : "ExportReceipts", null, head);
            if (receiptId == -1) throw new Exception("Không thể tạo phiếu");

            for (Line l : lines) {
                Cursor c = db.rawQuery(
                        "SELECT Quantity FROM Products WHERE ProductID=?",
                        new String[]{String.valueOf(l.productId)});
                int current;
                try {
                    if (!c.moveToFirst()) {
                        throw new Exception("Không tìm thấy: " + l.label);
                    }
                    current = c.getInt(0);
                } finally {
                    c.close();
                }

                int newQty = isImport ? current + l.qty : current - l.qty;
                if (newQty < 0) {
                    throw new Exception("Không đủ tồn kho cho " + l.label +
                            " (còn " + current + ", xuất " + l.qty + ")");
                }

                ContentValues detail = new ContentValues();
                detail.put(isImport ? "ImportID" : "ExportID", receiptId);
                detail.put("ProductID", l.productId);
                detail.put("Quantity", l.qty);
                detail.put("Price", l.price);
                if (db.insert(isImport ? "ImportDetails" : "ExportDetails",
                        null, detail) == -1) {
                    throw new Exception("Không thể lưu chi tiết phiếu");
                }

                ContentValues upd = new ContentValues();
                upd.put("Quantity", newQty);
                db.update("Products", upd, "ProductID=?",
                        new String[]{String.valueOf(l.productId)});
            }

            db.setTransactionSuccessful();
            return receiptId;
        } finally {
            db.endTransaction();
        }
    }

    /** Lịch sử phiếu gần đây dạng chuỗi hiển thị. */
    public List<String> getRecentReceipts(boolean isImport, int limit) {
        String t = isImport ? "ImportReceipts" : "ExportReceipts";
        String d = isImport ? "ImportDetails" : "ExportDetails";
        String idCol = isImport ? "ImportID" : "ExportID";
        String dateCol = isImport ? "ImportDate" : "ExportDate";

        List<String> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT r." + idCol + ", r." + dateCol + ", " +
                        "COALESCE(u.FullName, u.Username, '-'), r.TotalAmount, " +
                        "COALESCE(r.Note,''), " +
                        "(SELECT COUNT(*) FROM " + d + " x WHERE x." + idCol +
                        " = r." + idCol + ") " +
                        "FROM " + t + " r LEFT JOIN Users u ON r.UserID = u.UserID " +
                        "ORDER BY r." + idCol + " DESC LIMIT " + limit, null);
        try {
            while (c.moveToNext()) {
                list.add("Phiếu #" + c.getInt(0) + " - " + c.getString(1) +
                        "\nNgười lập: " + c.getString(2) +
                        "\nSố mặt hàng: " + c.getInt(5) +
                        " | Tổng tiền: " + String.format(Locale.US, "%,.0f", c.getDouble(3)) +
                        (c.getString(4).isEmpty() ? "" : "\nGhi chú: " + c.getString(4)));
            }
        } finally {
            c.close();
        }
        return list;
    }

    // =====================================================================
    // KIỂM KÊ
    // =====================================================================

    public static class CheckLine {
        public int productId;
        public int system;
        public int actual;
        public String note;
    }

    /**
     * Lưu phiếu kiểm kê. Nếu adjustStock = true thì cập nhật tồn kho
     * theo số lượng thực tế đã đếm.
     */
    public long saveInventoryCheck(List<CheckLine> lines, String note,
                                   boolean adjustStock, int userId) throws Exception {
        if (lines.isEmpty()) throw new Exception("Chưa có sản phẩm nào được kiểm kê");

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues head = new ContentValues();
            head.put("CheckDate", now());
            if (userId > 0) head.put("UserID", userId);
            head.put("Note", note);
            head.put("Adjusted", adjustStock ? 1 : 0);

            long checkId = db.insert("InventoryChecks", null, head);
            if (checkId == -1) throw new Exception("Không thể tạo phiếu kiểm kê");

            for (CheckLine l : lines) {
                ContentValues d = new ContentValues();
                d.put("CheckID", checkId);
                d.put("ProductID", l.productId);
                d.put("SystemQuantity", l.system);
                d.put("ActualQuantity", l.actual);
                d.put("Difference", l.actual - l.system);
                d.put("Note", l.note);
                if (db.insert("InventoryDetails", null, d) == -1) {
                    throw new Exception("Không thể lưu chi tiết kiểm kê");
                }

                if (adjustStock) {
                    ContentValues upd = new ContentValues();
                    upd.put("Quantity", l.actual);
                    db.update("Products", upd, "ProductID=?",
                            new String[]{String.valueOf(l.productId)});
                }
            }

            db.setTransactionSuccessful();
            return checkId;
        } finally {
            db.endTransaction();
        }
    }

    /** {id, ngày, người kiểm, số dòng, số dòng lệch, đã điều chỉnh (0/1)}. */
    public List<String[]> getCheckHistory(int limit) {
        List<String[]> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ic.CheckID, ic.CheckDate, " +
                        "COALESCE(u.FullName, u.Username, '-'), " +
                        "COUNT(d.DetailID), " +
                        "COALESCE(SUM(CASE WHEN d.Difference != 0 THEN 1 ELSE 0 END),0), " +
                        "ic.Adjusted " +
                        "FROM InventoryChecks ic " +
                        "LEFT JOIN Users u ON ic.UserID = u.UserID " +
                        "LEFT JOIN InventoryDetails d ON ic.CheckID = d.CheckID " +
                        "GROUP BY ic.CheckID " +
                        "ORDER BY ic.CheckID DESC LIMIT " + limit, null);
        try {
            while (c.moveToNext()) {
                list.add(new String[]{
                        String.valueOf(c.getInt(0)), c.getString(1), c.getString(2),
                        String.valueOf(c.getInt(3)), String.valueOf(c.getInt(4)),
                        String.valueOf(c.getInt(5))});
            }
        } finally {
            c.close();
        }
        return list;
    }

    /** Thông tin đầu phiếu: {ngày, người kiểm, ghi chú, đã điều chỉnh}. */
    public String[] getCheckHeader(long checkId) {
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT ic.CheckDate, COALESCE(u.FullName, u.Username, '-'), " +
                        "COALESCE(ic.Note,''), ic.Adjusted " +
                        "FROM InventoryChecks ic " +
                        "LEFT JOIN Users u ON ic.UserID = u.UserID " +
                        "WHERE ic.CheckID=?", new String[]{String.valueOf(checkId)});
        try {
            if (c.moveToFirst()) {
                return new String[]{c.getString(0), c.getString(1),
                        c.getString(2), String.valueOf(c.getInt(3))};
            }
        } finally {
            c.close();
        }
        return null;
    }

    /**
     * Chi tiết phiếu: {mã, tên, hệ thống, thực tế, chênh lệch, đơn giá, ghi chú}.
     */
    public List<String[]> getCheckDetails(long checkId) {
        List<String[]> list = new ArrayList<>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT p.ProductCode, p.ProductName, d.SystemQuantity, " +
                        "d.ActualQuantity, d.Difference, p.UnitPrice, COALESCE(d.Note,'') " +
                        "FROM InventoryDetails d " +
                        "JOIN Products p ON d.ProductID = p.ProductID " +
                        "WHERE d.CheckID=? " +
                        "ORDER BY ABS(d.Difference) DESC, p.ProductName",
                new String[]{String.valueOf(checkId)});
        try {
            while (c.moveToNext()) {
                list.add(new String[]{
                        c.getString(0), c.getString(1),
                        String.valueOf(c.getInt(2)), String.valueOf(c.getInt(3)),
                        String.valueOf(c.getInt(4)), String.valueOf(c.getDouble(5)),
                        c.getString(6)});
            }
        } finally {
            c.close();
        }
        return list;
    }
}
