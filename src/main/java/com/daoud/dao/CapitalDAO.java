package com.daoud.dao;

import com.daoud.db.DatabaseManager_online;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

/**
 * "معرفة رأس المال" (ميزان المراجعة المبسّط): أربع بنود منفصلة بيعرضهم
 * عم داود مع بعض عشان ياخد صورة سريعة عن وضعه المالي، من غير ما نجمعهم
 * في رقم نهائي واحد (كل بند بيفضل واضح لوحده):
 *   1. الفلوس عند المصانع   (getFactoryReceivables)
 *   2. النقدية معانا         (getTotalCashOnHand)
 *   3. المستحق للموردين      (getSupplierPayables)
 *   4. المصاريف              (getTotalExpenses، بفلترة فترة)
 *
 * كل الحسابات دي بتتعمل باستعلام SQL واحد مجمّع لكل المصانع/الموردين مع
 * بعض (مش لوب بيفتح اتصال منفصل لكل مصنع/مورد لوحده) — عشان مع عدد
 * موردين/مصانع كبير، اللوب كان بيعمل مئات الاتصالات المتتالية بقاعدة
 * البيانات على نفس الشاشة وده كان بيضغط على الـ connection pool
 * (HikariCP) ويسبب "Connection is not available" وتهنيج البرنامج.
 */
public class CapitalDAO {

    public record CapitalSummary(double factoryReceivables, double cashOnHand,
                                 double supplierPayables, double expenses) {}

    /**
     * إجمالي الفلوس المستحقة بتاعت عم داود عند المصانع: مجموع رصيد كل مصنع
     * لو كان موجب بس (يعني المصنع مدين له ولسه ما اخدش الفلوس). لو مصنع
     * رصيده سالب (عم داود دفعله أكتر من المستحق، وهيتسدد بتوريد بضاعة
     * جديدة له) بيتجاهل تمامًا هنا ومش بينقص من الإجمالي — الرقم ده
     * "المستحق ليا" بس، مش صافي مقاصة بين كل المصانع.
     */
    public static double getFactoryReceivables() {
        return factoryReceivablesQuery(null);
    }

    public static double getFactoryReceivablesAsOf(LocalDate asOf) {
        return factoryReceivablesQuery(asOf);
    }

    private static double factoryReceivablesQuery(LocalDate asOf) {
        String dateFilterShip = asOf != null ? " AND shipment_date::text <= ?" : "";
        String dateFilterPay = asOf != null ? " AND payment_date::text <= ?" : "";
        String sql = "SELECT COALESCE(SUM(GREATEST(bal, 0)), 0) FROM (" +
                "  SELECT f.id, " +
                "    COALESCE((SELECT SUM(total_amount) FROM factory_shipments WHERE factory_id = f.id" + dateFilterShip + "), 0)" +
                "  - COALESCE((SELECT SUM(amount) FROM factory_payments WHERE factory_id = f.id" + dateFilterPay + "), 0) AS bal" +
                "  FROM factories f" +
                ") t";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int i = 1;
            if (asOf != null) {
                stmt.setString(i++, asOf.toString());
                stmt.setString(i++, asOf.toString());
            }
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    /**
     * إجمالي النقدية المتاحة دلوقتي في كل خزن البرنامج مع بعض (خزنة
     * الأدمين الرئيسية + خزنة كل مخزن)، بكل أنواع الدفع سوا
     * (كاش/بنك/محفظة/شيك) من غير أي فلترة بتاريخ — رصيد اللحظة الحالية.
     */
    public static double getTotalCashOnHand() {
        String sql = "SELECT COALESCE(SUM(CASE WHEN direction='in' THEN amount ELSE -amount END), 0) " +
                "FROM vault_transactions";
        try (Connection conn = DatabaseManager_online.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    public static double getCashOnHandAsOf(LocalDate asOf) {
        String sql = "SELECT COALESCE(SUM(CASE WHEN direction='in' THEN amount ELSE -amount END), 0) " +
                "FROM vault_transactions WHERE transaction_date::text <= ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, asOf.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    /**
     * إجمالي المستحق للموردين (اللي عم داود لسه مديون بيه): مجموع رصيد كل
     * مورد لو كان سالب بس. الأرضية (floor) مستقلة تمامًا ومش داخلة في
     * الحساب ده إطلاقًا — بالظبط زي ما اتفقنا وقت تصحيح معادلة رصيد
     * المورد. رصيد موجب لمورد (المورد مدين لعم داود) بيتجاهل هنا برضو
     * لنفس السبب اللي في الفلوس عند المصانع.
     */
    public static double getSupplierPayables() {
        return supplierPayablesQuery(null);
    }

    public static double getSupplierPayablesAsOf(LocalDate asOf) {
        return supplierPayablesQuery(asOf);
    }

    private static double supplierPayablesQuery(LocalDate asOf) {
        String dateFilterW = asOf != null ? " AND withdrawal_date::text <= ?" : "";
        String dateFilterF = asOf != null ? " AND transaction_date::text <= ?" : "";
        String dateFilterP = asOf != null ? " AND transaction_date::text <= ?" : "";
        String sql = "SELECT COALESCE(SUM(CASE WHEN bal < 0 THEN -bal ELSE 0 END), 0) FROM (" +
                "  SELECT s.id, " +
                "    (COALESCE((SELECT SUM(amount) FROM supplier_withdrawals WHERE supplier_id = s.id" + dateFilterW + "), 0)" +
                "   + COALESCE((SELECT SUM(amount) FROM supplier_floor_transactions WHERE supplier_id = s.id AND direction = 'out'" + dateFilterF + "), 0))" +
                "  - COALESCE((SELECT SUM((gross_weight - deduction_kg) * price_per_kg) FROM supplier_transactions WHERE supplier_id = s.id" + dateFilterP + "), 0) AS bal" +
                "  FROM suppliers s" +
                ") t";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            int i = 1;
            if (asOf != null) {
                stmt.setString(i++, asOf.toString());
                stmt.setString(i++, asOf.toString());
                stmt.setString(i++, asOf.toString());
            }
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    /**
     * إجمالي المصاريف المسجلة في كل خزن البرنامج في فترة معيّنة (من - لحد)،
     * يعني كل حركة "خروج" من أي خزنة اتسجلت وقتها "الصرف لمين" = "مصاريف"
     * (category بتبدأ بـ "مصاريف: ")، بغض النظر عن نوع الدفع.
     */
    public static double getTotalExpenses(LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM vault_transactions " +
                "WHERE direction = 'out' AND category LIKE 'مصاريف:%' " +
                "AND transaction_date::text >= ? AND transaction_date::text <= ?";
        try (Connection conn = DatabaseManager_online.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, from.toString());
            stmt.setString(2, to.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            System.err.println("Error: " + e.getMessage());
        }
        return 0;
    }

    public static CapitalSummary getSummary(LocalDate expensesFrom, LocalDate expensesTo) {
        return new CapitalSummary(
                getFactoryReceivables(),
                getTotalCashOnHand(),
                getSupplierPayables(),
                getTotalExpenses(expensesFrom, expensesTo)
        );
    }

    /**
     * رأس المال "كرقم واحد" في تاريخ معيّن (asOf) — مستخدمة بس عشان نقارن
     * رصيد نهاية شهر بنهاية شهر تاني ونعرف هل في نمو (ربح حقيقي) ولا لأ.
     * المعادلة: رأس المال = النقدية + المستحق عند المصانع - المستحق للموردين
     * (بنفس قواعد التجاهل المستخدمة في البنود المنفصلة فوق، بس هنا بنحسبها
     * كل واحدة "لغاية تاريخ معيّن" مش "لحد دلوقتي").
     */
    public static double getCapitalAsOf(LocalDate asOf) {
        return getCashOnHandAsOf(asOf) + getFactoryReceivablesAsOf(asOf) - getSupplierPayablesAsOf(asOf);
    }
}