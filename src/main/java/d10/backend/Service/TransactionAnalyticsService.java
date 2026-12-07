package d10.backend.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import d10.backend.DTO.CashRegister.CashRegisterTransactionDTO;
import d10.backend.DTO.Data.TransactionAnalyticsDTO;
import d10.backend.DTO.Data.TransactionPeriodTotalDTO;
import d10.backend.DTO.Data.TransactionTagTotalDTO;
import d10.backend.Mapper.CashRegisterMapper;
import d10.backend.Model.CashRegister;
import d10.backend.Model.CashRegisterTransaction;
import lombok.RequiredArgsConstructor;

/**
 * Cash register transactions sliced by period, register, direction and tags,
 * for the "Transacciones" section of the data page.
 *
 * Currencies are never mixed: with no register filter only the peso registers
 * (cash and digital) are read, and USD is asked for on its own. Transactions
 * written before the registers were split carry no register and count as
 * cash, as everywhere else.
 */
@Service
@RequiredArgsConstructor
public class TransactionAnalyticsService {

    /** How several tags filter: transactions carrying all of them, or any. */
    public enum TagMatch {
        ALL, ANY
    }

    public enum SortField {
        DATE, AMOUNT
    }

    private static final int MAX_PAGE_SIZE = 100;

    private final MongoTemplate mongoTemplate;

    /**
     * What to read. {@code from} is inclusive and {@code to} exclusive; both
     * are null to read every transaction. {@code byDay} splits the series by
     * day instead of by month.
     */
    public record Filter(LocalDate from, LocalDate to, boolean byDay, List<String> tagIds, TagMatch match,
            CashRegister.CashRegisterType registerType, CashRegisterTransaction.TransactionType direction) {
    }

    /**
     * The filter for one month of a year, a whole year (the current one when
     * none is given) or, with {@code allTime}, every transaction recorded.
     */
    public static Filter filter(Integer year, Integer month, boolean allTime, List<String> tagIds, TagMatch match,
            CashRegister.CashRegisterType registerType, CashRegisterTransaction.TransactionType direction) {
        List<String> tags = tagIds == null ? List.of()
                : tagIds.stream().filter(id -> id != null && !id.isBlank()).distinct().toList();
        TagMatch tagMatch = match != null ? match : TagMatch.ALL;
        if (allTime) {
            return new Filter(null, null, false, tags, tagMatch, registerType, direction);
        }
        int y = year != null ? year : LocalDate.now().getYear();
        if (month == null) {
            LocalDate from = LocalDate.of(y, 1, 1);
            return new Filter(from, from.plusYears(1), false, tags, tagMatch, registerType, direction);
        }
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("month must be between 1 and 12");
        }
        LocalDate from = LocalDate.of(y, month, 1);
        return new Filter(from, from.plusMonths(1), true, tags, tagMatch, registerType, direction);
    }

    public TransactionAnalyticsDTO summarize(Filter filter) {
        List<CashRegisterTransaction> transactions = mongoTemplate.find(
                new Query(criteria(filter, true)), CashRegisterTransaction.class);

        double[] totals = new double[4]; // in, out, in count, out count
        for (CashRegisterTransaction t : transactions) {
            if (t.getType() == CashRegisterTransaction.TransactionType.IN) {
                totals[0] += amountOf(t);
                totals[2]++;
            } else if (t.getType() == CashRegisterTransaction.TransactionType.OUT) {
                totals[1] += amountOf(t);
                totals[3]++;
            }
        }

        double periodIn = totals[0];
        double periodOut = totals[1];
        if (!filter.tagIds().isEmpty()) {
            // The same slice without the tags, to read the tagged one as a share.
            Query untagged = new Query(criteria(filter, false));
            untagged.fields().include("type").include("amount");
            periodIn = 0;
            periodOut = 0;
            for (CashRegisterTransaction t : mongoTemplate.find(untagged, CashRegisterTransaction.class)) {
                if (t.getType() == CashRegisterTransaction.TransactionType.IN) {
                    periodIn += amountOf(t);
                } else if (t.getType() == CashRegisterTransaction.TransactionType.OUT) {
                    periodOut += amountOf(t);
                }
            }
        }

        return new TransactionAnalyticsDTO(
                round2(totals[0]),
                round2(totals[1]),
                (int) totals[2],
                (int) totals[3],
                round2(periodIn),
                round2(periodOut),
                filter.byDay() ? "DAY" : "MONTH",
                periods(filter, transactions),
                byTag(filter, transactions));
    }

    /** The matching transactions, a page at a time. */
    public Page<CashRegisterTransactionDTO> list(Filter filter, SortField sortField, Sort.Direction direction,
            int page, int size) {
        Sort sort = sortField == SortField.AMOUNT
                // Equal amounts fall back to the newest first.
                ? Sort.by(direction, "amount").and(Sort.by(Sort.Direction.DESC, "dateTime"))
                : Sort.by(direction, "dateTime");
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), sort);

        Query query = new Query(criteria(filter, true));
        long total = mongoTemplate.count(query, CashRegisterTransaction.class);
        List<CashRegisterTransaction> transactions = mongoTemplate.find(query.with(pageable),
                CashRegisterTransaction.class);
        return new PageImpl<>(transactions, pageable, total).map(CashRegisterMapper::toDTO);
    }

    private static Criteria criteria(Filter filter, boolean withTags) {
        List<Criteria> criteria = new ArrayList<>();
        if (filter.from() != null) {
            criteria.add(Criteria.where("dateTime")
                    .gte(filter.from().atStartOfDay())
                    .lt(filter.to().atStartOfDay()));
        }
        CashRegister.CashRegisterType register = filter.registerType();
        if (register == null) {
            criteria.add(Criteria.where("registerType").ne(CashRegister.CashRegisterType.USD.name()));
        } else if (register == CashRegister.CashRegisterType.PAPER) {
            criteria.add(new Criteria().orOperator(
                    Criteria.where("registerType").is(register.name()),
                    Criteria.where("registerType").is(null)));
        } else {
            criteria.add(Criteria.where("registerType").is(register.name()));
        }
        if (filter.direction() != null) {
            criteria.add(Criteria.where("type").is(filter.direction().name()));
        }
        if (withTags && !filter.tagIds().isEmpty()) {
            criteria.add(filter.match() == TagMatch.ALL
                    ? Criteria.where("tagIds").all(filter.tagIds())
                    : Criteria.where("tagIds").in(filter.tagIds()));
        }
        return new Criteria().andOperator(criteria);
    }

    /**
     * Totals per day or month, zero filled from the start of the period (or
     * the first transaction, for all time) up to today.
     */
    private static List<TransactionPeriodTotalDTO> periods(Filter filter, List<CashRegisterTransaction> transactions) {
        LocalDate first;
        LocalDate last = LocalDate.now();
        if (filter.from() != null) {
            first = filter.from();
            if (filter.to().minusDays(1).isBefore(last)) {
                last = filter.to().minusDays(1);
            }
        } else {
            first = transactions.stream()
                    .filter(t -> t.getDateTime() != null)
                    .map(t -> t.getDateTime().toLocalDate())
                    .min(Comparator.naturalOrder())
                    .orElse(null);
            if (first == null) {
                return List.of();
            }
        }

        Map<LocalDate, double[]> buckets = new TreeMap<>(); // in, out, count
        for (LocalDate d = bucketOf(filter, first); !d.isAfter(bucketOf(filter, last));
                d = filter.byDay() ? d.plusDays(1) : d.plusMonths(1)) {
            buckets.put(d, new double[3]);
        }
        for (CashRegisterTransaction t : transactions) {
            if (t.getDateTime() != null) {
                add(buckets.computeIfAbsent(bucketOf(filter, t.getDateTime().toLocalDate()), k -> new double[3]), t);
            }
        }

        List<TransactionPeriodTotalDTO> periods = new ArrayList<>();
        buckets.forEach((date, b) -> periods.add(new TransactionPeriodTotalDTO(
                date.getYear(),
                date.getMonthValue(),
                filter.byDay() ? date.getDayOfMonth() : null,
                round2(b[0]),
                round2(b[1]),
                (int) b[2])));
        return periods;
    }

    /**
     * Totals per tag, a transaction counting under each of its tags. With
     * {@code ALL}, the tags filtered by are on every transaction and are left
     * out; transactions with no other tag fall in the untagged bucket.
     */
    private static List<TransactionTagTotalDTO> byTag(Filter filter, List<CashRegisterTransaction> transactions) {
        Set<String> skipped = filter.match() == TagMatch.ALL ? new HashSet<>(filter.tagIds()) : Set.of();
        Map<String, double[]> byTag = new HashMap<>(); // in, out, count
        double[] untagged = new double[3];
        for (CashRegisterTransaction t : transactions) {
            List<String> tags = t.getTagIds() == null ? List.of()
                    : t.getTagIds().stream().filter(id -> !skipped.contains(id)).distinct().toList();
            if (tags.isEmpty()) {
                add(untagged, t);
            }
            for (String id : tags) {
                add(byTag.computeIfAbsent(id, k -> new double[3]), t);
            }
        }

        List<TransactionTagTotalDTO> totals = new ArrayList<>();
        byTag.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<String, double[]> e) -> e.getValue()[0] + e.getValue()[1])
                        .reversed())
                .forEach(e -> totals.add(new TransactionTagTotalDTO(e.getKey(),
                        round2(e.getValue()[0]), round2(e.getValue()[1]), (int) e.getValue()[2])));
        if (untagged[2] > 0) {
            totals.add(new TransactionTagTotalDTO(null, round2(untagged[0]), round2(untagged[1]), (int) untagged[2]));
        }
        return totals;
    }

    private static LocalDate bucketOf(Filter filter, LocalDate date) {
        return filter.byDay() ? date : date.withDayOfMonth(1);
    }

    private static void add(double[] bucket, CashRegisterTransaction t) {
        if (t.getType() == CashRegisterTransaction.TransactionType.IN) {
            bucket[0] += amountOf(t);
        } else if (t.getType() == CashRegisterTransaction.TransactionType.OUT) {
            bucket[1] += amountOf(t);
        }
        bucket[2]++;
    }

    private static double amountOf(CashRegisterTransaction t) {
        return t.getAmount() != null ? t.getAmount() : 0.0;
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

}
