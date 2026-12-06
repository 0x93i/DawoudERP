package com.daoud.dao;

import com.daoud.db.DatabaseManager_online;
import com.daoud.model.Supplier;
import com.daoud.model.Warehouse;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WarehouseDAO {

    public static List<Warehouse> getAllWarehouses() {
        List<Warehouse> list = new ArrayList<>();
        String sql = """
            SELECT w.id, w.name, w.manager_user_id, u.username as manager_name
            FROM warehouses w
            LEFT JOIN users u ON w.manager_user_id = u.id
            ORDER BY w.name
        """;
        try (Connection conn = DatabaseManager_online.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Warehouse(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getInt("manager_user_id"),
                        rs.getString("manager_name")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return list;
    }

    public static void addWarehouse(String name, int managerUserId) {
        String sql = "INSERT INTO warehouses (name, manager_user_id) VALUES (?, ?)";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setInt(2, managerUserId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    /**
     * بتغيّر مسؤول المخزن لمستخدم تاني (بتستبدل أي مسؤول حالي). بتستخدم
     * لما عم داود يضيف مستخدم جديد كـ"مسؤول مخزن" ويحدد مخزن موجود يبقى
     * مسؤول عنه، أو لما يحب يغيّر مسؤول مخزن قائم.
     */
    public static void updateWarehouseManager(int warehouseId, int managerUserId) {
        String sql = "UPDATE warehouses SET manager_user_id = ? WHERE id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, managerUserId);
            stmt.setInt(2, warehouseId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    /** بتشيل مسؤول المخزن الحالي (لو هو انتقل لمخزن تاني أو بقى أدمن). */
    public static void clearWarehouseManager(int warehouseId) {
        String sql = "UPDATE warehouses SET manager_user_id = NULL WHERE id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    public static void deleteWarehouse(int id) {
        // حذف الخزنة المرتبطة
        String deleteVault = "DELETE FROM vaults WHERE owner_type = 'warehouse' AND owner_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement vStmt = conn.prepareStatement(deleteVault)) {
            vStmt.setInt(1, id);
            vStmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error deleting vault: " + e.getMessage());
        }

        // حذف المخزن
        String sql = "DELETE FROM warehouses WHERE id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    public static List<String> getAllManagers() {
        List<String> list = new ArrayList<>();
        String sql = "SELECT id || '|' || username FROM users ORDER BY username";
        try (Connection conn = DatabaseManager_online.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(rs.getString(1));
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return list;
    }

//    public static void assignSupplierToWarehouse(int warehouseId, int supplierId) {
//        String sql = "INSERT OR IGNORE INTO warehouse_suppliers (warehouse_id, supplier_id) VALUES (?, ?)";
//        try (Connection conn = DatabaseManager_online.getConnection();
//             PreparedStatement stmt = conn.prepareStatement(sql)) {
//            stmt.setInt(1, warehouseId);
//            stmt.setInt(2, supplierId);
//            stmt.executeUpdate();
//        } catch (SQLException e) {
//            System.err.println("Error: " + e.getMessage());
//        }
//    }

    public static void assignSupplierToWarehouse(int warehouseId, int supplierId) {
        String sql = """
        INSERT INTO warehouse_suppliers (warehouse_id, supplier_id)
        VALUES (?, ?)
        ON CONFLICT (warehouse_id, supplier_id) DO NOTHING
        """;

        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, warehouseId);
            stmt.setInt(2, supplierId);

            int rows = stmt.executeUpdate();

            System.out.println(
                    "Supplier assignment result: " + rows + " row(s) inserted."
            );

        } catch (SQLException e) {
            System.err.println(
                    "Error assigning supplier to warehouse: " + e.getMessage()
            );
            e.printStackTrace();
        }
    }

    public static void removeSupplierFromWarehouse(int warehouseId, int supplierId) {
        String sql = "DELETE FROM warehouse_suppliers WHERE warehouse_id = ? AND supplier_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            stmt.setInt(2, supplierId);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    public static List<String> getSuppliersOfWarehouse(int warehouseId) {
        List<String> list = new ArrayList<>();
        String sql = """
            SELECT s.id || '|' || s.name FROM suppliers s
            JOIN warehouse_suppliers ws ON s.id = ws.supplier_id
            WHERE ws.warehouse_id = ?
        """;
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) list.add(rs.getString(1));
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return list;
    }

    public static Warehouse getWarehouseByManager(int managerUserId) {
        String sql = """
            SELECT w.id, w.name, w.manager_user_id, u.username as manager_name
            FROM warehouses w
            LEFT JOIN users u ON w.manager_user_id = u.id
            WHERE w.manager_user_id = ?
            LIMIT 1
        """;
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, managerUserId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return new Warehouse(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getInt("manager_user_id"),
                        rs.getString("manager_name")
                );
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return null;
    }

    public static List<Supplier> getSuppliersByWarehouse(int warehouseId) {
        List<Supplier> list = new ArrayList<>();
        String sql = """
            SELECT s.id, s.name, s.phone, s.sector, s.floor_amount, s.floor_date, s.supplier_no
            FROM suppliers s
            JOIN warehouse_suppliers ws ON s.id = ws.supplier_id
            WHERE ws.warehouse_id = ?
            ORDER BY s.supplier_no NULLS LAST, s.name
        """;
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(new Supplier(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("phone"),
                        rs.getString("sector"),
                        rs.getDouble("floor_amount"),
                        rs.getString("floor_date"),
                        rs.getInt("supplier_no")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return list;
    }

    /**
     * تسجيل نقل بضاعة من مخزن لمخزن تاني (مثلاً مخزن شكري بيودي لمخزن محمد).
     * بيتسجل في جدول warehouse_transfers المستقل عشان النقل الداخلي ده مالوش
     * مورد حقيقي يتسجل بيه زي warehouse_stock_entries العادي.
     */
    public static void recordWarehouseTransfer(int fromWarehouseId, int toWarehouseId,
                                               double green, double colored, double white, double waste,
                                               double pricePerKg, double purchaseTotal,
                                               double costLoading, double costWorkers, double costFuel, double costTransport, double costOther,
                                               int recordedBy) {
        double totalCost = costLoading + costWorkers + costFuel + costTransport + costOther;
        double landedTotal = purchaseTotal + totalCost;
        String sql = "INSERT INTO warehouse_transfers " +
                "(from_warehouse_id, to_warehouse_id, weight_green, weight_colored, weight_white, weight_waste, " +
                "price_per_kg, purchase_total, cost_loading, cost_workers, cost_fuel, cost_transport, cost_other, " +
                "total_cost, landed_total, recorded_by) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, fromWarehouseId);
            stmt.setInt(2, toWarehouseId);
            stmt.setDouble(3, green);
            stmt.setDouble(4, colored);
            stmt.setDouble(5, white);
            stmt.setDouble(6, waste);
            stmt.setDouble(7, pricePerKg);
            stmt.setDouble(8, purchaseTotal);
            stmt.setDouble(9, costLoading);
            stmt.setDouble(10, costWorkers);
            stmt.setDouble(11, costFuel);
            stmt.setDouble(12, costTransport);
            stmt.setDouble(13, costOther);
            stmt.setDouble(14, totalCost);
            stmt.setDouble(15, landedTotal);
            stmt.setInt(16, recordedBy);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    /** إجمالي الوزن الداخل للمخزن ده عن طريق تحويلات من مخازن تانية. */
    public static double getIncomingTransfersWeight(int warehouseId) {
        String sql = "SELECT COALESCE(SUM(weight_green + weight_colored + weight_white + weight_waste), 0) AS total " +
                "FROM warehouse_transfers WHERE to_warehouse_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble("total");
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    public static int getWarehouseBySupplier(int supplierId) {
        String sql = "SELECT warehouse_id FROM warehouse_suppliers WHERE supplier_id = ? LIMIT 1";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, supplierId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getInt("warehouse_id");
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return -1;
    }

    /** سطر واحد في تفصيل "مديون لمخزن كام" — المخزن اللي بعت البضاعة + إجمالي تكلفتها لسه مش متسددة. */
    public record TransferDebtRow(String fromWarehouseName, double amount) {}

    /**
     * إجمالي الفلوس "على" المخزن ده (مش رصيد خزنته — ده حساب تاني تمامًا):
     *   - supplierDebt: إجمالي اللي لسه متسددش لموردي المخزن ده (مجموع كل
     *     مورد لوحده لو رصيده سالب، يعني عم داود لسه مديون له؛ من غير ما
     *     نقاص منها أي رصيد موجب لمورد تاني، عشان الرقم يفضل واضح = "اللي
     *     لسه واجب علينا"، مش صافي مقاص).
     *   - transferDebt: إجمالي تكلفة البضاعة (purchase + تكاليف تشغيل)
     *     اللي اتنقلت للمخزن ده من مخازن تانية (warehouse_transfers)، ولسه
     *     مفيش طريقة تسديد مسجلة في البرنامج، فالرقم ده إجمالي تاريخي
     *     للعرض بس دلوقتي، مديون بيه المخزن المرسِل نفسه (مش عم داود).
     */
    public static WarehouseDebt getWarehouseDebt(int warehouseId) {
        // ملحوظة أداء: الحساب ده كان قبل كده بيعمل استعلام لجلب موردين
        // المخزن، وبعدين لوب بينادي SupplierDAO.getSupplierBalance لكل
        // مورد لوحده (كل نداية بتفتح اتصال جديد بالقاعدة) — بالظبط نفس
        // مشكلة الأداء اللي كانت في CapitalDAO قبل إصلاحها، وبتبقى أبطأ
        // كل ما عدد موردين المخزن يزيد. اتحول هنا لاستعلام SQL واحد مجمّع
        // بنفس معادلة SupplierDAO.getSupplierBalance بالظبط (withdrawals +
        // floor_out - purchases)، بيحسب كل موردين المخزن مع بعض دفعة واحدة.
        double supplierDebt;
        String supplierDebtSql = "SELECT COALESCE(SUM(CASE WHEN bal < 0 THEN -bal ELSE 0 END), 0) FROM (" +
                "  SELECT s.id, " +
                "    (COALESCE((SELECT SUM(amount) FROM supplier_withdrawals WHERE supplier_id = s.id), 0)" +
                "   + COALESCE((SELECT SUM(amount) FROM supplier_floor_transactions WHERE supplier_id = s.id AND direction = 'out'), 0))" +
                "  - COALESCE((SELECT SUM((gross_weight - deduction_kg) * price_per_kg) FROM supplier_transactions WHERE supplier_id = s.id), 0) AS bal" +
                "  FROM suppliers s" +
                "  WHERE s.id IN (SELECT supplier_id FROM warehouse_suppliers WHERE warehouse_id = ?)" +
                ") t";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(supplierDebtSql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            supplierDebt = rs.next() ? rs.getDouble(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
            supplierDebt = 0;
        }

        double transferDebt = 0;
        List<TransferDebtRow> breakdown = new ArrayList<>();
        String sql = "SELECT w.name AS from_name, COALESCE(SUM(t.landed_total), 0) AS total " +
                "FROM warehouse_transfers t JOIN warehouses w ON w.id = t.from_warehouse_id " +
                "WHERE t.to_warehouse_id = ? GROUP BY w.name ORDER BY w.name";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                double amount = rs.getDouble("total");
                transferDebt += amount;
                breakdown.add(new TransferDebtRow(rs.getString("from_name"), amount));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        return new WarehouseDebt(supplierDebt, transferDebt, breakdown);
    }

    public record WarehouseDebt(double supplierDebt, double transferDebt, List<TransferDebtRow> transferBreakdown) {
        public double total() { return supplierDebt + transferDebt; }
    }

    /**
     * نفس حساب getWarehouseDebt لكن لكل المخازن مع بعض دفعة واحدة (استعلامين
     * SQL بس، مجمّعين بـ GROUP BY) — مستخدمة في شاشة "قائمة المخازن" عشان
     * نعرض مستحقات كل مخزن جنبه من غير ما نعمل نداية DAO لوحدها لكل مخزن
     * (كان ده سبب تأخر تحميل صفحة المخازن مع زيادة عدد المخازن/الموردين).
     * التفصيل (transferBreakdown) مش محسوب هنا (قايمة فاضية) — مطلوب بس في
     * صفحة تفاصيل المخزن اللي لسه بتنادي getWarehouseDebt العادي لمخزن واحد.
     */
    public static Map<Integer, WarehouseDebt> getAllWarehouseDebts() {
        Map<Integer, Double> supplierDebts = new HashMap<>();
        String supplierSql = "SELECT ws.warehouse_id, " +
                "COALESCE(SUM(CASE WHEN b.bal < 0 THEN -b.bal ELSE 0 END), 0) AS supplier_debt " +
                "FROM warehouse_suppliers ws JOIN (" +
                "  SELECT s.id, " +
                "    (COALESCE((SELECT SUM(amount) FROM supplier_withdrawals WHERE supplier_id = s.id), 0)" +
                "   + COALESCE((SELECT SUM(amount) FROM supplier_floor_transactions WHERE supplier_id = s.id AND direction = 'out'), 0))" +
                "  - COALESCE((SELECT SUM((gross_weight - deduction_kg) * price_per_kg) FROM supplier_transactions WHERE supplier_id = s.id), 0) AS bal" +
                "  FROM suppliers s" +
                ") b ON b.id = ws.supplier_id " +
                "GROUP BY ws.warehouse_id";
        Map<Integer, Double> transferDebts = new HashMap<>();
        String transferSql = "SELECT to_warehouse_id, COALESCE(SUM(landed_total), 0) AS transfer_debt " +
                "FROM warehouse_transfers GROUP BY to_warehouse_id";

        try (Connection conn = DatabaseManager_online.getConnection()) {
            try (PreparedStatement stmt = conn.prepareStatement(supplierSql);
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) supplierDebts.put(rs.getInt("warehouse_id"), rs.getDouble("supplier_debt"));
            }
            try (PreparedStatement stmt = conn.prepareStatement(transferSql);
                 ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) transferDebts.put(rs.getInt("to_warehouse_id"), rs.getDouble("transfer_debt"));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        Map<Integer, WarehouseDebt> result = new HashMap<>();
        for (Warehouse w : getAllWarehouses()) {
            result.put(w.getId(), new WarehouseDebt(
                    supplierDebts.getOrDefault(w.getId(), 0.0),
                    transferDebts.getOrDefault(w.getId(), 0.0),
                    new ArrayList<>()
            ));
        }
        return result;
    }

    /**
     * "السجلات" الموحدة لمخزن معيّن: بتجمع كل حركات البضاعة اللي حصلت
     * عليه في جدول واحد مرتب بالتاريخ (الأحدث الأول) — دخول بضاعة من
     * مورد (warehouse_stock_entries)، خروج بضاعة (warehouse_stock_exits)،
     * ونقل بضاعة بين المخازن سواء وارد للمخزن ده أو صادر منه
     * (warehouse_transfers). كل سطر بييجي كـ HistoryTable.Row جاهز
     * للعرض مباشرة في مكون HistoryTable الموجود.
     */
    public static List<com.daoud.ui.HistoryTable.Row> getWarehouseHistory(int warehouseId) {
        List<com.daoud.ui.HistoryTable.Row> rows = new ArrayList<>();

        // ── دخول بضاعة من مورد ──
        String entriesSql = "SELECT e.entry_date, e.total_weight, s.name AS supplier_name " +
                "FROM warehouse_stock_entries e LEFT JOIN suppliers s ON s.id = e.supplier_id " +
                "WHERE e.warehouse_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(entriesSql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                String date = String.valueOf(rs.getDate("entry_date"));
                String supplierName = rs.getString("supplier_name");
                rows.add(new com.daoud.ui.HistoryTable.Row("دخول",
                        date, "دخول",
                        "من المورد: " + (supplierName != null ? supplierName : "—"),
                        String.format("%.0f", rs.getDouble("total_weight")),
                        "—"));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        // ── خروج بضاعة ──
        String exitsSql = "SELECT exit_date, weight_green, weight_colored, weight_white, weight_waste, " +
                "destination, exit_value FROM warehouse_stock_exits WHERE warehouse_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(exitsSql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                String date = String.valueOf(rs.getDate("exit_date"));
                double totalKg = rs.getDouble("weight_green") + rs.getDouble("weight_colored")
                        + rs.getDouble("weight_white") + rs.getDouble("weight_waste");
                String destination = rs.getString("destination");
                rows.add(new com.daoud.ui.HistoryTable.Row("خروج",
                        date, "خروج",
                        "إلى: " + (destination != null ? destination : "—"),
                        String.format("%.0f", totalKg),
                        String.format("%.0f", rs.getDouble("exit_value"))));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        // ── نقل بضاعة وارد (من مخازن تانية للمخزن ده) ──
        String incomingSql = "SELECT t.transfer_date, t.weight_green, t.weight_colored, t.weight_white, " +
                "t.weight_waste, t.landed_total, w.name AS from_name " +
                "FROM warehouse_transfers t JOIN warehouses w ON w.id = t.from_warehouse_id " +
                "WHERE t.to_warehouse_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(incomingSql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                String date = String.valueOf(rs.getDate("transfer_date"));
                double totalKg = rs.getDouble("weight_green") + rs.getDouble("weight_colored")
                        + rs.getDouble("weight_white") + rs.getDouble("weight_waste");
                rows.add(new com.daoud.ui.HistoryTable.Row("نقل وارد",
                        date, "نقل وارد",
                        "من مخزن: " + rs.getString("from_name"),
                        String.format("%.0f", totalKg),
                        String.format("%.0f", rs.getDouble("landed_total"))));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        // ── نقل بضاعة صادر (من المخزن ده لمخازن تانية) ──
        String outgoingSql = "SELECT t.transfer_date, t.weight_green, t.weight_colored, t.weight_white, " +
                "t.weight_waste, t.landed_total, w.name AS to_name " +
                "FROM warehouse_transfers t JOIN warehouses w ON w.id = t.to_warehouse_id " +
                "WHERE t.from_warehouse_id = ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(outgoingSql)) {
            stmt.setInt(1, warehouseId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                String date = String.valueOf(rs.getDate("transfer_date"));
                double totalKg = rs.getDouble("weight_green") + rs.getDouble("weight_colored")
                        + rs.getDouble("weight_white") + rs.getDouble("weight_waste");
                rows.add(new com.daoud.ui.HistoryTable.Row("نقل صادر",
                        date, "نقل صادر",
                        "إلى مخزن: " + rs.getString("to_name"),
                        String.format("%.0f", totalKg),
                        String.format("%.0f", rs.getDouble("landed_total"))));
            }
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }

        // ترتيب تنازلي بالتاريخ (الأحدث أولاً) — صيغة التاريخ yyyy-mm-dd
        // فبيترتب صح نصيًا من غير ما نحتاج نحوله لـ LocalDate.
        rows.sort((a, b) -> b.values[0].compareTo(a.values[0]));

        return rows;
    }
}