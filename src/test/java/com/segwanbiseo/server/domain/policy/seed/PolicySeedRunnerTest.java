package com.segwanbiseo.server.domain.policy.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.segwanbiseo.server.domain.item.entity.ItemSubcategory;
import com.segwanbiseo.server.domain.item.entity.TaxClass;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.AllowanceRule;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.ItemSelector;
import com.segwanbiseo.server.domain.tax.calculator.dto.policy.TaxStep;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PolicySeedRunnerTest {

    private final PolicySeedReader reader = mock(PolicySeedReader.class);
    private final PolicySeedRegistrar registrar = mock(PolicySeedRegistrar.class);
    private final PolicySeedRunner runner = new PolicySeedRunner(reader, registrar);

    @Test
    void 한_정책의_등록이_실패해도_나머지는_등록한다() {
        PolicySeed broken = mock(PolicySeed.class);
        PolicySeed valid = mock(PolicySeed.class);
        when(reader.readAll()).thenReturn(List.of(broken, valid));
        when(registrar.register(broken)).thenThrow(new IllegalStateException("등록 실패"));

        runner.run(null);

        verify(registrar).register(valid);
    }

    @Test
    void 파일을_읽지_못해도_서버_시작을_막지_않는다() {
        when(reader.readAll()).thenThrow(new UncheckedIOException(new IOException("읽기 실패")));

        assertThatCode(() -> runner.run(null)).doesNotThrowAnyException();
    }

    // 분류 이름이 틀리면 그 규칙은 조용히 적용되지 않으므로 파일마다 확인한다
    @Test
    void 정책_파일의_분류_이름은_모두_실제_분류다() {
        List<String> subcategories = Arrays.stream(ItemSubcategory.values()).map(Enum::name).toList();
        List<String> taxClasses = Arrays.stream(TaxClass.values()).map(Enum::name).toList();

        assertThat(new PolicySeedReader().readAll()).isNotEmpty().allSatisfy(seed -> {
            List<ItemSelector> selectors = Stream.concat(seed.allowanceRules().stream().map(AllowanceRule::selector),
                seed.taxSteps().stream().map(TaxStep::selector)).toList();
            assertThat(selectors).flatExtracting(ItemSelector::subcategories).isSubsetOf(subcategories);
            assertThat(selectors).flatExtracting(ItemSelector::taxClasses).isSubsetOf(taxClasses);
        });
    }
}
