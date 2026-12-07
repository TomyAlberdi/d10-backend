package d10.backend.Controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import d10.backend.DTO.RevenueBasisEnum;
import d10.backend.DTO.SortByEnum;
import d10.backend.DTO.TimeSpanEnum;
import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;
import d10.backend.Service.DataService;
import d10.backend.Service.StockAnalyticsService;
import d10.backend.Service.TransactionAnalyticsService;
import lombok.RequiredArgsConstructor;

/**
 * Analytics endpoints.
 *
 * Every sales figure takes an optional {@code basis} telling it which invoice
 * statuses count as revenue, so two charts on the same screen can no longer
 * disagree about the same month. COLLECTED (the default) is money actually
 * taken; DELIVERED adds DEUDA, the sales that left the building unpaid;
 * QUOTED adds PENDIENTE and is for demand analysis only.
 *
 * Contract: monthly series take a {@code year}, everything else takes an
 * optional {@code from}/{@code to} range.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/data")
public class DataController {

    private final DataService dataService;
    private final StockAnalyticsService stockAnalyticsService;
    private final TransactionAnalyticsService transactionAnalyticsService;

    // ---------------------------------------------------------------- sales

    /**
     * Monthly income of a year, zero filled.
     *
     * Income is the money the month collected: the invoices the basis counts
     * plus whatever has already been paid on the ones still owing, reported
     * apart as {@code debtPayments} so the chart can show both.
     */
    @GetMapping("/yearly-sales/{year}")
    public ResponseEntity<?> getYearlySalesData(
            @PathVariable Integer year,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getYearlySalesData(year, basis));
    }

    /**
     * Monthly sales of one or more years, for a year over year comparison.
     *
     * @param years comma separated, e.g. {@code ?years=2025,2026}
     */
    @GetMapping("/sales/monthly")
    public ResponseEntity<?> getMonthlySales(
            @RequestParam(value = "years", required = false) List<Integer> years,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getMonthlySales(years, basis));
    }

    /**
     * Monthly ticket and m2 metrics of a year, zero filled: average ticket in
     * $, average ticket in m2 and average price per m2.
     *
     * @param year defaults to the current year
     * @param category optional, matched ignoring case
     * @param subcategory optional; with a category, both must match
     */
    @GetMapping("/sales/monthly-metrics")
    public ResponseEntity<?> getMonthlySalesMetrics(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "subcategory", required = false) String subcategory,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getMonthlySalesMetrics(year, category, subcategory, basis));
    }

    /**
     * The same metrics folded over one period: a whole year by default (year
     * to date for the current one), one month of it with {@code month}, or
     * every sale ever made with {@code allTime=true}.
     *
     * @param year defaults to the current year
     * @param month optional, 1-12, within {@code year}
     * @param allTime when true, {@code year} and {@code month} are ignored
     */
    @GetMapping("/sales/metrics-summary")
    public ResponseEntity<?> getSalesMetricsSummary(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "allTime", defaultValue = "false") boolean allTime,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getSalesMetricsSummary(year, month, allTime, basis));
    }

    /**
     * Years that hold at least one invoice, most recent first. Lets the year
     * selector be built from the data instead of hardcoded.
     */
    @GetMapping("/available-years")
    public ResponseEntity<?> getAvailableYears() {
        return ResponseEntity.ok(dataService.getAvailableYears());
    }

    /**
     * Headline figures of a period, each against the preceding period of equal
     * length. Omit the range for the current year to date.
     */
    @GetMapping("/kpi/summary")
    public ResponseEntity<?> getKpiSummary(
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getKpiSummary(from, to, basis));
    }

    /**
     * Revenue split across the catalog, by category or subcategory.
     */
    @GetMapping("/revenue/by-category")
    public ResponseEntity<?> getRevenueByCategory(
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "level", defaultValue = "CATEGORY") DataService.CategoryLevelEnum level,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getRevenueByCategory(from, to, level, basis));
    }

    /**
     * Revenue by payment method, month by month.
     */
    @GetMapping("/revenue/by-payment-method")
    public ResponseEntity<?> getRevenueByPaymentMethod(
            @RequestParam(value = "year") Integer year,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getRevenueByPaymentMethod(year, basis));
    }

    // ------------------------------------------------------- product ranking

    /**
     * The 15 best selling products for a time span and sort criteria.
     *
     * @param month optional, 1-12: rank that month of the current year
     * instead of the time span
     */
    @GetMapping("/best-selling-products/{timeSpan}/{sortBy}")
    public ResponseEntity<?> getBestSellingProducts(
            @PathVariable TimeSpanEnum timeSpan,
            @PathVariable SortByEnum sortBy,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getBestSellingProducts(timeSpan, month, sortBy, basis));
    }

    /**
     * The 5 best selling products of a category.
     */
    @GetMapping("/top-by-category")
    public ResponseEntity<?> getTop5ByCategory(
            @RequestParam(value = "category") String category,
            @RequestParam(value = "sortBy") SortByEnum sortBy,
            @RequestParam(value = "timespan") TimeSpanEnum timespan,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getTop5ByCategory(category, sortBy, timespan, basis));
    }

    /**
     * The 5 best selling products of a subcategory.
     */
    @GetMapping("/top-by-subcategory")
    public ResponseEntity<?> getTop5BySubcategory(
            @RequestParam(value = "subcategory") String subcategory,
            @RequestParam(value = "sortBy") SortByEnum sortBy,
            @RequestParam(value = "timespan") TimeSpanEnum timespan,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getTop5BySubcategory(subcategory, sortBy, timespan, basis));
    }

    /**
     * The 10 best selling products of a given month, optionally filtered by
     * category or subcategory. The subtotal on each product line is used, not
     * the invoice total.
     */
    @GetMapping("/best-selling-products/monthly")
    public ResponseEntity<?> getBestSellingProductsByMonth(
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "subcategory", required = false) String subcategory,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getBestSellingProductsByMonth(month, category, subcategory, basis));
    }

    // ---------------------------------------------------------- receivables

    /**
     * Outstanding balance on delivered but unpaid sales, by age in days.
     */
    @GetMapping("/receivables/aging")
    public ResponseEntity<?> getReceivablesAging() {
        return ResponseEntity.ok(dataService.getReceivablesAging());
    }

    /**
     * Clients ranked by what they still owe.
     */
    @GetMapping("/receivables/top-clients")
    public ResponseEntity<?> getTopDebtors(
            @RequestParam(value = "limit", defaultValue = "10") Integer limit) {
        return ResponseEntity.ok(dataService.getTopDebtors(limit));
    }

    // ----------------------------------------------------------- cash / clients

    /**
     * Monthly cash in, cash out and net movement of a year.
     *
     * @param registerType optional; omit to total every register, bearing in
     * mind that USD holds a different currency than PAPER and DIGITAL.
     */
    @GetMapping("/cash-flow/monthly")
    public ResponseEntity<?> getMonthlyCashFlow(
            @RequestParam(value = "year") Integer year,
            @RequestParam(value = "registerType", required = false) CashRegister.CashRegisterType registerType) {
        return ResponseEntity.ok(dataService.getMonthlyCashFlow(year, registerType));
    }

    /**
     * Totals, a day or month series and a per-tag breakdown of the cash
     * register transactions matching the filters.
     *
     * Period: {@code month} of {@code year} (current year by default), the
     * whole year, or every transaction with {@code allTime=true}. {@code tag}
     * repeats; {@code match=ALL} (default) keeps transactions carrying every
     * tag, {@code ANY} those carrying at least one. Without
     * {@code registerType} only the peso registers are read, since USD holds
     * another currency.
     */
    @GetMapping("/transactions/summary")
    public ResponseEntity<?> getTransactionSummary(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "allTime", defaultValue = "false") boolean allTime,
            @RequestParam(value = "tag", required = false) List<String> tags,
            @RequestParam(value = "match", defaultValue = "ALL") TransactionAnalyticsService.TagMatch match,
            @RequestParam(value = "registerType", required = false) CashRegister.CashRegisterType registerType,
            @RequestParam(value = "direction", required = false) CashRegisterTransaction.TransactionType direction) {
        return ResponseEntity.ok(transactionAnalyticsService.summarize(TransactionAnalyticsService.filter(
                year, month, allTime, tags, match, registerType, direction)));
    }

    /**
     * The transactions behind /transactions/summary, same filters, a page at a
     * time, by date or amount.
     */
    @GetMapping("/transactions/list")
    public ResponseEntity<?> getTransactionList(
            @RequestParam(value = "year", required = false) Integer year,
            @RequestParam(value = "month", required = false) Integer month,
            @RequestParam(value = "allTime", defaultValue = "false") boolean allTime,
            @RequestParam(value = "tag", required = false) List<String> tags,
            @RequestParam(value = "match", defaultValue = "ALL") TransactionAnalyticsService.TagMatch match,
            @RequestParam(value = "registerType", required = false) CashRegister.CashRegisterType registerType,
            @RequestParam(value = "direction", required = false) CashRegisterTransaction.TransactionType direction,
            @RequestParam(value = "sort", defaultValue = "DATE") TransactionAnalyticsService.SortField sort,
            @RequestParam(value = "order", defaultValue = "DESC") Sort.Direction order,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(transactionAnalyticsService.list(TransactionAnalyticsService.filter(
                year, month, allTime, tags, match, registerType, direction), sort, order, page, size));
    }

    /**
     * Clients ranked by revenue over a period.
     */
    @GetMapping("/clients/top")
    public ResponseEntity<?> getTopClients(
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "limit", defaultValue = "10") Integer limit,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getTopClients(from, to, limit, basis));
    }

    // --------------------------------------------------------------- suppliers

    /**
     * Revenue, margin and immobilised stock per supplier.
     */
    @GetMapping("/providers/performance")
    public ResponseEntity<?> getProviderPerformance(
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "basis", defaultValue = "COLLECTED") RevenueBasisEnum basis) {
        return ResponseEntity.ok(dataService.getProviderPerformance(from, to, basis));
    }

    // ------------------------------------------------------------------- stock

    /**
     * Stock on hand valued at cost and at list price.
     */
    @GetMapping("/stock/valuation")
    public ResponseEntity<?> getStockValuation(
            @RequestParam(value = "groupBy", defaultValue = "CATEGORY") StockAnalyticsService.StockGroupByEnum groupBy) {
        return ResponseEntity.ok(stockAnalyticsService.getStockValuation(groupBy));
    }

    /**
     * How many times each product sold through its stock over the period.
     */
    @GetMapping("/stock/turnover")
    public ResponseEntity<?> getStockTurnover(
            @RequestParam(value = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(value = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(value = "limit", defaultValue = "40") Integer limit) {
        return ResponseEntity.ok(stockAnalyticsService.getStockTurnover(from, to, limit));
    }

    /**
     * Products holding stock that have not moved out in the given number of days.
     */
    @GetMapping("/stock/dead")
    public ResponseEntity<?> getDeadStock(
            @RequestParam(value = "daysWithoutSale", defaultValue = "90") Integer daysWithoutSale) {
        return ResponseEntity.ok(stockAnalyticsService.getDeadStock(daysWithoutSale));
    }

    // ----------------------------------------------------------------- catalog

    /**
     * How much of the catalog is missing the fields the other charts rely on.
     */
    @GetMapping("/catalog/quality")
    public ResponseEntity<?> getCatalogQuality() {
        return ResponseEntity.ok(stockAnalyticsService.getCatalogQuality());
    }

}
