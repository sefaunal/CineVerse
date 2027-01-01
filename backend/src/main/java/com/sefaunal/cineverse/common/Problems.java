package com.sefaunal.cineverse.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;

import java.net.URI;
import java.util.Map;

final class Problems {

    private static final URI BLANK = URI.create("about:blank");

    private Problems() {
    }

    static ProblemDetail of(HttpStatusCode status) {
        return of(status, switch (status.value()) {
            case 400 -> "İstek geçersiz.";
            case 401 -> "Bu işlem için giriş yapmalısınız.";
            case 403 -> "Bu işlem için yetkiniz yok ya da güvenlik anahtarı eksik. Sayfayı yenileyip tekrar deneyin.";
            case 404 -> "Aradığınız kayıt bulunamadı.";
            case 405 -> "Bu adres istenen işlemi desteklemiyor.";
            case 406 -> "İstenen yanıt biçimi desteklenmiyor.";
            case 409 -> "Kayıt başka bir kayıtla çakışıyor.";
            case 413 -> "Dosya çok büyük. En çok 15 MB yükleyebilirsiniz.";
            case 415 -> "Gönderilen içerik türü desteklenmiyor.";
            case 503 -> "Hizmet şu anda kullanılamıyor.";
            default -> status.is5xxServerError() ? "Beklenmeyen bir hata oluştu." : "İstek işlenemedi.";
        }, Map.of());
    }

    static ProblemDetail invalid(Map<String, String> errors) {
        return of(HttpStatus.BAD_REQUEST, "Gönderilen bilgiler geçersiz.", errors);
    }

    static ProblemDetail of(HttpStatusCode status, String detail, Map<String, String> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(BLANK);
        problem.setTitle(switch (status.value()) {
            case 400 -> "Geçersiz istek";
            case 401 -> "Oturum gerekli";
            case 403 -> "Erişim engellendi";
            case 404 -> "Bulunamadı";
            case 405 -> "Desteklenmeyen yöntem";
            case 406 -> "Desteklenmeyen biçim";
            case 409 -> "Çakışma";
            case 413 -> "Dosya çok büyük";
            case 415 -> "Desteklenmeyen tür";
            case 429 -> "Çok fazla deneme";
            case 503 -> "Hizmet yoğun";
            default -> status.is5xxServerError() ? "Sunucu hatası" : "İstek işlenemedi";
        });
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }
}
