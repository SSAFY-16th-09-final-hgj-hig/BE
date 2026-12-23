package com.segwanbiseo.server.domain.tax.service;

import com.segwanbiseo.server.domain.exchange.service.ExchangeRateService;
import com.segwanbiseo.server.domain.exchange.service.RateQuote;
import com.segwanbiseo.server.domain.item.entity.ItemCategory;
import com.segwanbiseo.server.domain.item.entity.PurchaseItem;
import com.segwanbiseo.server.domain.item.repository.PurchaseItemRepository;
import com.segwanbiseo.server.domain.policy.entity.CoverageLevel;
import com.segwanbiseo.server.domain.policy.entity.CustomsJurisdiction;
import com.segwanbiseo.server.domain.policy.entity.PolicyVersion;
import com.segwanbiseo.server.domain.policy.service.PolicyReader;
import com.segwanbiseo.server.domain.recipient.entity.Recipient;
import com.segwanbiseo.server.domain.recipient.service.RecipientReader;
import com.segwanbiseo.server.domain.tax.calculator.TaxCalculator;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.CalculationRequest;
import com.segwanbiseo.server.domain.tax.calculator.dto.input.TaxableItem;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.PolicySnapshot;
import com.segwanbiseo.server.domain.tax.dto.response.CalculationStatus;
import com.segwanbiseo.server.domain.tax.dto.response.ExcludedItemResponse;
import com.segwanbiseo.server.domain.tax.dto.response.ExcludedItemResponse.Reason;
import com.segwanbiseo.server.domain.trip.service.TripEntry;
import com.segwanbiseo.server.domain.trip.service.TripTravelerService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 여행 원장을 계산 엔진에 연결한다: 입국 국가 -> 관할 -> 승인된 정책 -> 환율 환산 -> 계산.
 * 정책과 환율의 기준일은 입국일이다.
 */
@Component
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TripTaxCalculator {

    private final TripTravelerService travelerService;
    private final PurchaseItemRepository itemRepository;
    private final PolicyReader policyReader;
    private final ExchangeRateService exchangeRateService;
    private final RecipientReader recipientReader;
    private final TaxCalculator taxCalculator;

    /**
     * @param required 계산에 넣을 카테고리의 최소 지원 수준. 이보다 낮은 카테고리의 품목은 빼고 따로 알린다
     */
    public TripTaxResult calculate(Long memberId, Long tripId, CoverageLevel required) {
        TripEntry entry = travelerService.getEntry(memberId, tripId);
        TripTaxResult.TripTaxResultBuilder result = TripTaxResult.builder().entry(entry);

        String entryCountry = entry.conditions().entryCountry();
        if (entryCountry == null) {
            return result.status(CalculationStatus.ENTRY_COUNTRY_REQUIRED).build();
        }
        Optional<CustomsJurisdiction> found = policyReader.findJurisdictionByCountry(entryCountry);
        if (found.isEmpty()) {
            return result.status(CalculationStatus.JURISDICTION_NOT_SUPPORTED).build();
        }
        CustomsJurisdiction jurisdiction = found.get();
        Map<ItemCategory, CoverageLevel> coverages = coverages(jurisdiction);
        result.jurisdiction(jurisdiction).coverages(coverages);

        Optional<PolicyVersion> version =
            policyReader.findApplicableVersion(jurisdiction.getCode(), entry.entryDate());
        if (version.isEmpty()) {
            return result.status(CalculationStatus.POLICY_NOT_AVAILABLE).build();
        }
        PolicySnapshot policy = policyReader.toSnapshot(version.get());

        Converter converter = new Converter(policy, entry.entryDate());
        Map<Long, PurchaseItem> purchases = new LinkedHashMap<>();
        List<TaxableItem> taxables = new ArrayList<>();
        List<ExcludedItemResponse> excluded = new ArrayList<>();
        for (PurchaseItem item : itemRepository.search(tripId, null, null, null, null)) {
            CoverageLevel coverage = coverages.get(item.getCategory());
            if (coverage.compareTo(required) < 0) {
                excluded.add(exclude(item, coverage, Reason.NOT_SUPPORTED));
                continue;
            }
            Optional<TaxableItem> taxable = converter.convert(item);
            if (taxable.isEmpty()) {
                excluded.add(exclude(item, coverage, Reason.EXCHANGE_RATE_NOT_FOUND));
                continue;
            }
            purchases.put(item.getId(), item);
            taxables.add(taxable.get());
        }

        Long selfId = recipientReader.findSelf(memberId).map(Recipient::getId)
            .orElse(TripTaxResult.NO_SELF_RECIPIENT);
        return result.status(CalculationStatus.AVAILABLE)
            .version(version.get())
            .policy(policy)
            .purchases(purchases)
            .taxables(taxables)
            .excluded(excluded)
            .quotes(converter.usedQuotes())
            .calculation(taxCalculator.calculate(
                new CalculationRequest(policy, entry.conditions(), taxables, selfId)))
            .build();
    }

    private Map<ItemCategory, CoverageLevel> coverages(CustomsJurisdiction jurisdiction) {
        Map<ItemCategory, CoverageLevel> coverages = new EnumMap<>(ItemCategory.class);
        for (ItemCategory category : ItemCategory.values()) {
            coverages.put(category, policyReader.coverageOf(jurisdiction, category));
        }
        return coverages;
    }

    private static ExcludedItemResponse exclude(PurchaseItem item, CoverageLevel coverage, Reason reason) {
        return new ExcludedItemResponse(item.getId(), item.getItemName(), item.getCategory(), coverage, reason);
    }

    /**
     * 품목 금액을 한도 통화와 세금 통화로 환산한다. 같은 통화의 환율은 한 번만 조회한다.
     */
    private final class Converter {

        private final PolicySnapshot policy;
        private final LocalDate date;
        private final Map<String, Optional<RateQuote>> quotes = new LinkedHashMap<>();

        private Converter(PolicySnapshot policy, LocalDate date) {
            this.policy = policy;
            this.date = date;
        }

        private Optional<TaxableItem> convert(PurchaseItem item) {
            Optional<RateQuote> toLimit = quote(item.getCurrency(), policy.limitCurrency());
            Optional<RateQuote> toTax = quote(item.getCurrency(), policy.taxCurrency());
            if (toLimit.isEmpty() || toTax.isEmpty()) {
                return Optional.empty();
            }
            BigDecimal price = item.getTotalPrice();
            return Optional.of(new TaxableItem(
                item.getId(),
                item.getRecipient().getId(),
                item.getCategory(),
                item.getSubcategory() == null ? null : item.getSubcategory().name(),
                item.getEffectiveGroupKey(),
                item.getTaxClass() == null ? null : item.getTaxClass().name(),
                item.getQuantity(),
                toLimit.get().convert(price),
                toTax.get().convert(price),
                item.getVolumeMl(),
                item.getMassGram(),
                item.getPiecesPerUnit() == null ? null : BigDecimal.valueOf(item.getPiecesPerUnit()),
                item.getAlcoholPercent(),
                item.isArrivalDomestic()));
        }

        private Optional<RateQuote> quote(String from, String to) {
            return quotes.computeIfAbsent(from + to,
                key -> exchangeRateService.findQuote(from, to, date, policy.jurisdictionCode()));
        }

        /**
         * 같은 통화끼리의 환산(1:1)은 뺀다
         */
        private List<RateQuote> usedQuotes() {
            return quotes.values().stream().flatMap(Optional::stream)
                .filter(quote -> !quote.legs().isEmpty()).toList();
        }
    }
}
