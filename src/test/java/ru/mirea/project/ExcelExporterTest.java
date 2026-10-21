package ru.mirea.project;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.mirea.project.model.*;
import ru.mirea.project.util.ExcelExporter;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
class ExcelExporterTest {
    @TempDir Path directory;
    @Test void writesReadableWorkbookWithDuration() throws Exception {
        Path file = directory.resolve("report.xlsx");
        ExcelExporter.exportBookingsToExcel(List.of(new Booking(1,2,"Йога","Тренер",LocalDateTime.of(2027,1,1,10,0),BookingStatus.PLANNED,60,"YOGA")),file.toString());
        try (var input = Files.newInputStream(file); var book = new XSSFWorkbook(input)) {
            assertEquals(1, book.getSheetAt(0).getLastRowNum());
            assertEquals("Тренер", book.getSheetAt(0).getRow(1).getCell(3).getStringCellValue());
            assertEquals(60, book.getSheetAt(0).getRow(1).getCell(6).getNumericCellValue());
        }
    }
}
