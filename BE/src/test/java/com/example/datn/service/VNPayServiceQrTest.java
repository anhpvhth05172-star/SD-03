package com.example.datn.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.datn.config.VNPayConfig;
import com.example.datn.dto.HoaDon.HoaDonDTO;
import com.example.datn.dto.HoaDon.HoaDonRequest;
import com.example.datn.dto.VNPayPaymentResponse;
import com.example.datn.entity.HoaDon;
import com.example.datn.repository.HoaDonRepository;
import com.example.datn.repository.LichSuHoaDonRepository;
import com.example.datn.repository.PhuongThucThanhToanRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VNPayServiceQrTest {

    private final VNPayConfig vnPayConfig = mock(VNPayConfig.class);
    private final HoaDonService hoaDonService = mock(HoaDonService.class);
    private final HoaDonRepository hoaDonRepository = mock(HoaDonRepository.class);
    private final LichSuHoaDonRepository lichSuHoaDonRepository = mock(LichSuHoaDonRepository.class);
    private final PhuongThucThanhToanRepository ptttRepository = mock(PhuongThucThanhToanRepository.class);
    private final EmailService emailService = mock(EmailService.class);

    private final VNPayService vnPayService = new VNPayService(
        vnPayConfig,
        hoaDonService,
        hoaDonRepository,
        lichSuHoaDonRepository,
        ptttRepository,
        emailService
    );

    @BeforeEach
    void setUp() {
        when(vnPayConfig.getVnpVersion()).thenReturn("2.1.0");
        when(vnPayConfig.getVnpCommand()).thenReturn("pay");
        when(vnPayConfig.getVnpTmnCode()).thenReturn("TESTTMN1");
        when(vnPayConfig.getVnpReturnUrl()).thenReturn("http://localhost:5173/vnpay-return");
        when(vnPayConfig.getVnpHashSecret()).thenReturn("SECRETKEY1234567890");
        when(vnPayConfig.getVnpPayUrl()).thenReturn("https://sandbox.vnpayment.vn/paymentv2/vpcpay.html");
    }

    @Test
    void createPaymentAndUrl_SetsFormattedTransferContentInResponseAndQrUrl() {
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        when(httpRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        HoaDonRequest req = new HoaDonRequest();
        req.setTenKhachHang("  Nguyễn   Văn A ");

        HoaDonDTO created = HoaDonDTO.builder()
            .id(12L)
            .maHoaDon("HD261214001")
            .tenKhachHang("Nguyễn Văn A")
            .tienSauGiamGia(new BigDecimal("450000"))
            .build();
        when(hoaDonService.create(any(HoaDonRequest.class))).thenReturn(created);

        VNPayPaymentResponse resp = vnPayService.createPaymentAndUrl(httpRequest, req);

        String expectedMemo = "Nguyễn Văn A trả tiền hóa đơn HD261214001";
        String expectedEncoded = URLEncoder.encode(expectedMemo, StandardCharsets.UTF_8).replace("+", "%20");

        assertThat(resp.getTransferContent()).isEqualTo(expectedMemo);
        assertThat(resp.getQrUrl()).contains("amount=450000");
        assertThat(resp.getQrUrl()).contains("addInfo=" + expectedEncoded);
        assertThat(resp.getQrUrl()).contains("accountName=POLYSHOES%20STORE");
    }

    @Test
    void retryPaymentAndUrl_SetsFormattedTransferContentAndFallbackWhenNameBlank() {
        HttpServletRequest httpRequest = mock(HttpServletRequest.class);
        when(httpRequest.getRemoteAddr()).thenReturn("127.0.0.1");

        HoaDon hdNamed = new HoaDon();
        hdNamed.setId(22L);
        hdNamed.setMaHoaDon("HD261214002");
        hdNamed.setTenKhachHang("Trần Thị Bình");
        hdNamed.setTrangThai("CHO_THANH_TOAN");
        hdNamed.setDaXoa(false);
        hdNamed.setTienSauGiamGia(new BigDecimal("320000"));
        when(hoaDonRepository.findById(22L)).thenReturn(Optional.of(hdNamed));
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));

        VNPayPaymentResponse respNamed = vnPayService.retryPaymentAndUrl(httpRequest, 22L, null);
        assertThat(respNamed.getTransferContent()).isEqualTo("Trần Thị Bình trả tiền hóa đơn HD261214002");
        assertThat(respNamed.getQrUrl()).contains(
            "addInfo=" + URLEncoder.encode("Trần Thị Bình trả tiền hóa đơn HD261214002", StandardCharsets.UTF_8).replace("+", "%20")
        );

        HoaDon hdAnon = new HoaDon();
        hdAnon.setId(23L);
        hdAnon.setMaHoaDon("HD261214003");
        hdAnon.setTenKhachHang("   ");
        hdAnon.setTrangThai("CHO_THANH_TOAN");
        hdAnon.setDaXoa(false);
        hdAnon.setTienSauGiamGia(new BigDecimal("190000"));
        when(hoaDonRepository.findById(23L)).thenReturn(Optional.of(hdAnon));

        VNPayPaymentResponse respAnon = vnPayService.retryPaymentAndUrl(httpRequest, 23L, null);
        assertThat(respAnon.getTransferContent()).isEqualTo("Khách hàng trả tiền hóa đơn HD261214003");
    }

    @Test
    void sepayWebhook_MatchesInvoiceCodeInsideCustomerTransferSentence() {
        HoaDon hd = new HoaDon();
        hd.setId(30L);
        hd.setMaHoaDon("HD261214009");
        hd.setTrangThai("CHO_THANH_TOAN");
        hd.setTienSauGiamGia(new BigDecimal("500000"));
        when(hoaDonRepository.findByMaHoaDon("HD261214009")).thenReturn(Optional.of(hd));
        when(hoaDonRepository.findById(30L)).thenReturn(Optional.of(hd));
        when(hoaDonRepository.save(any(HoaDon.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> result = vnPayService.xuLyWebhookSepay(
            Map.of(
                "transferType", "in",
                "transferAmount", 500000,
                "content", "Nguyễn Văn A trả tiền hóa đơn HD261214009"
            ),
            null
        );

        assertThat(result.get("matched")).isEqualTo(true);
        assertThat(result.get("paid")).isEqualTo(true);
        assertThat(result.get("maHoaDon")).isEqualTo("HD261214009");
    }
}
