package com.hamburgueria.web;

import com.hamburgueria.service.DateRange;
import com.hamburgueria.service.PoiOrderReportWriter;
import com.hamburgueria.service.SalesDashboardService;
import com.hamburgueria.service.SalesHistoryService;
import com.hamburgueria.web.ApiException;
import com.hamburgueria.web.dto.SalesDtos;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminSalesController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final SalesDashboardService salesDashboardService;
    private final SalesHistoryService salesHistoryService;

    public AdminSalesController(
            SalesDashboardService salesDashboardService, SalesHistoryService salesHistoryService) {
        this.salesDashboardService = salesDashboardService;
        this.salesHistoryService = salesHistoryService;
    }

    @GetMapping("/dashboard")
    public SalesDtos.SalesDashboard dashboard(@RequestParam String from, @RequestParam String to) {
        return salesDashboardService.dashboard(DateRange.parse(from, to));
    }

    @GetMapping("/history/preview")
    public SalesDtos.HistoryPreview preview(@RequestParam String from, @RequestParam String to) {
        return salesHistoryService.preview(DateRange.parse(from, to));
    }

    @GetMapping("/history/export")
    public ResponseEntity<byte[]> export(@RequestParam String from, @RequestParam String to) {
        DateRange period = DateRange.parse(from, to);
        byte[] xlsx = salesHistoryService.export(period);
        if (!PoiOrderReportWriter.isXlsx(xlsx)) {
            throw new ApiException(500, "Não foi possível gerar o relatório XLSX. Nenhum pedido foi excluído.");
        }
        String filename = "historico-pedidos-" + period.from() + "-" + period.to() + ".xlsx";
        return ResponseEntity.ok()
                .contentType(XLSX)
                .contentLength(xlsx.length)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(xlsx);
    }

    @DeleteMapping("/history")
    public SalesDtos.HistoryDeleted clear(
            @RequestParam String from, @RequestParam String to, @RequestParam(defaultValue = "false") boolean confirm) {
        return salesHistoryService.clear(DateRange.parse(from, to), confirm);
    }
}
