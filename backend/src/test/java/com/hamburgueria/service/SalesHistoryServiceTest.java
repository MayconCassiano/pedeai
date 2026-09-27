package com.hamburgueria.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hamburgueria.domain.Order;
import com.hamburgueria.domain.OrderStatus;
import com.hamburgueria.repository.OrderIdempotencyRepository;
import com.hamburgueria.repository.OrderRepository;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.SalesDtos;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SalesHistoryServiceTest {

    @Mock
    OrderRepository orderRepository;

    @Mock
    OrderIdempotencyRepository orderIdempotencyRepository;

    @Mock
    OrderReportWriter reportWriter;

    @Mock
    SalesDashboardService salesDashboardService;

    @Test
    void clearRequiresConfirmation() {
        SalesHistoryService service = service();
        DateRange period = DateRange.parse("2026-09-01", "2026-09-27");
        assertThatThrownBy(() -> service.clear(period, false))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Confirme");
        verify(orderRepository, never()).deleteAll(anyList());
        verify(reportWriter, never()).write(any());
    }

    @Test
    void exportFailureDoesNotDeleteOrders() {
        SalesHistoryService service = service();
        DateRange period = DateRange.parse("2026-09-01", "2026-09-27");
        Order order = new Order();
        order.setPublicCode("0001");
        order.setOrderDate(LocalDate.of(2026, 9, 10));
        order.setStatus(OrderStatus.CONCLUIDO);
        when(orderRepository.findDeletableByPeriod(period.from(), period.to())).thenReturn(List.of(order));
        when(orderRepository.findWithLinesByIdIn(any())).thenReturn(List.of(order));
        when(salesDashboardService.dashboard(period))
                .thenReturn(new SalesDtos.SalesDashboard(
                        "2026-09-01",
                        "2026-09-27",
                        1,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        List.of(),
                        List.of()));
        when(reportWriter.write(any())).thenThrow(new IllegalStateException("xlsx"));

        assertThatThrownBy(() -> service.clear(period, true))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("XLSX");
        verify(orderIdempotencyRepository, never()).deleteByOrderIds(any());
        verify(orderRepository, never()).deleteAll(anyList());
    }

    private SalesHistoryService service() {
        return new SalesHistoryService(
                orderRepository, orderIdempotencyRepository, reportWriter, salesDashboardService);
    }
}
