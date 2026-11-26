package uz.klinika.common;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Excel ochadigan CSV: UTF-8 (BOM bilan, kirill va o'zbek harflari buzilmasin), ajratgich ";" (o'zbek/rus Excel'i shuni kutadi).
 * "=", "+", "-", "@" bilan boshlangan matnlar formula sifatida ishlamasligi uchun oldiga ' qo'yiladi.
 */
public final class Csv {

    private Csv() {
    }

    public static ResponseEntity<byte[]> response(String fileName, List<String> header, List<List<Object>> rows) {
        StringBuilder sb = new StringBuilder("﻿");
        // Sarlavhalar so'rov tilida (Accept-Language)
        sb.append(line(header.stream().map(h -> (Object) I18n.tr(h)).toList()));
        for (List<Object> row : rows) {
            sb.append(line(row));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String line(List<Object> cells) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(';');
            sb.append(cell(cells.get(i)));
        }
        return sb.append("\r\n").toString();
    }

    static String cell(Object value) {
        if (value == null) return "";
        String s = value instanceof BigDecimal bd ? bd.toPlainString() : value.toString();
        boolean numeric = value instanceof Number;
        if (!numeric && !s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
