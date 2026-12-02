package com.daoud.dao;

import com.daoud.db.DatabaseManager_online;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * تقرير "الأرباح والمصروفات" الشهري — بيورّي وجهين للصورة مع بعض:
 *
 * 1) الأرباح والمصروفات على أساس نقدي (بالفلوس اللي دخلت/خرجت فعليًا
 *    خلال الشهر، مش بتاريخ الشحنة أو المعاملة الأصلية):
 *      الإيراد = فلوس دخلت فعليًا من المصانع في الشهر (factory_payments).
 *      تكلفة البضاعة = فلوس اتدفعت فعليًا للموردين في الشهر (supplier_withdrawals).
 *      مرتبات/سحب العمال = إجمالي سحب العمال في الشهر (worker_withdrawals).
 *      مصاريف عامة = نفس بند "المصاريف" في معرفة رأس المال (CapitalDAO)، لنفس الشهر.
 *      نقل البضاعة بين المخازن مش داخل في الحساب ده خالص — نقل داخلي،
 *      والمخزن المستلم هو اللي بيحاسب على البضاعة دي لما يبيعها.
 *      صافي الربح (نقدي) = الإيراد - (تكلفة البضاعة + مرتبات العمال + المصاريف العامة).
 *
 * 2) التغيّر الحقيقي في رأس المال (ميزانية) بين بداية ونهاية الشهر:
 *      رصيد بداية الشهر = رأس المال (CapitalDAO.getCapitalAsOf) في آخر يوم
 *      في الشهر اللي قبله. رصيد نهاية الشهر = نفس الحساب لكن في آخر يوم في
 *      الشهر الحالي. الفرق بينهم هو النمو الحقيقي في رأس المال خلال الشهر
 *      ده (بياخد في الاعتبار كل حاجة: النقدية + اللي للمصانع - اللي
 *      للموردين)، مش بس حركة الكاش زي البند التاني فوق.
 */
public class ProfitDAO {

    public record MonthlyProfit(double revenue, double cogs, double workerCosts, double generalExpenses,
                                double openingCapital, double closingCapital) {
        public double totalExpenses() { return cogs + workerCosts + generalExpenses; }
        public double netProfit() { return revenue - totalExpenses(); }
        public double capitalChange() { return closingCapital - openingCapital; }
    }

    public static MonthlyProfit getMonthlyProfit(YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        LocalDate dayBeforeStart = from.minusDays(1);

        return new MonthlyProfit(
                sumDateRange("factory_payments", "payment_date", "amount", from, to),
                sumDateRange("supplier_withdrawals", "withdrawal_date", "amount", from, to),
                sumDateRange("worker_withdrawals", "withdrawal_date", "amount", from, to),
                CapitalDAO.getTotalExpenses(from, to),
                CapitalDAO.getCapitalAsOf(dayBeforeStart),
                CapitalDAO.getCapitalAsOf(to)
        );
    }

    private static double sumDateRange(String table, String dateCol, String amountCol, LocalDate from, LocalDate to) {
        String sql = "SELECT COALESCE(SUM(" + amountCol + "), 0) FROM " + table +
                " WHERE " + dateCol + "::text >= ? AND " + dateCol + "::text <= ?";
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
}