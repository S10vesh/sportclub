package ru.mirea.project.util;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.mirea.project.model.Booking;
import java.io.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
public class ExcelExporter {
    public static void exportBookingsToExcel(List<Booking> bookings, String filePath) throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Записи на тренировки");
            String[] headers = {"ID", "ID клиента", "Тренировка", "Тренер", "Дата и время", "Статус", "Длительность, мин", "Категория"};
            Row header = sheet.createRow(0);
            for (int i=0; i<headers.length; i++) header.createCell(i).setCellValue(headers[i]);
            int rowNumber=1;
            for (Booking b : bookings) {
                Row row=sheet.createRow(rowNumber++);
                row.createCell(0).setCellValue(Long.toString(b.getId()));
                row.createCell(1).setCellValue(Long.toString(b.getClientId()));
                row.createCell(2).setCellValue(b.getTrainingName());
                row.createCell(3).setCellValue(b.getCoachName());
                row.createCell(4).setCellValue(b.getTrainingDate().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")));
                row.createCell(5).setCellValue(b.getStatus().getDescription());
                row.createCell(6).setCellValue(b.getDurationMinutes());
                row.createCell(7).setCellValue(b.getCategory());
            }
            for (int i=0; i<headers.length; i++) sheet.autoSizeColumn(i);
            try (OutputStream output = new FileOutputStream(filePath)) { workbook.write(output); }
        }
    }
}
