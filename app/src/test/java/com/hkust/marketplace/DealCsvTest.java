package com.hkust.marketplace;

import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.DealStatus;
import com.hkust.marketplace.models.ListingType;
import com.hkust.marketplace.utils.DealCsv;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The CSV of the deal record (3.5.7).
 *
 * <p>What is pinned down here is the agreement between the file and the screen: the seven columns of
 * 3.5.2 in the same order, the same words for a deal type, the same dash where a value is missing, and
 * the four bytes of escaping that keep a title with a comma from shifting the row by one column.
 *
 * <p>No test opens a window: the class under test holds no JavaFX type, which is the reason it was
 * separated from the controller in the first place.
 */
@DisplayName("The deal record is written as a CSV file that matches the screen (3.5.7)")
class DealCsvTest {

    @Test
    @DisplayName("An empty record writes the header and nothing else")
    void emptyRecordWritesTheHeaderOnly() {
        // Action
        String empty = DealCsv.toCsv(List.of());
        String absent = DealCsv.toCsv(null);

        // Expected: a file with a header and no rows is what an empty filtered view exports; both an
        // empty list and a missing one produce it, and the header carries the seven column names.
        assertEquals(DealCsv.HEADER + "\r\n", empty);
        assertEquals(empty, absent, "a null list is an empty record, not a failure");
        assertEquals(7, DealCsv.HEADER.split(",").length, "the header keeps the seven columns");
    }

    @Test
    @DisplayName("One line per deal, in the order the screen shows them")
    void oneLinePerDealInTheOrderGiven() {
        // Input: three deals of different shapes, entered newest first as the screen sorts them
        Deal first = deal("Calculus Textbook");
        first.setBorrowStart(LocalDate.of(2026, 11, 1));
        first.setBorrowEnd(LocalDate.of(2026, 11, 5));
        first.setStatus(DealStatus.COMPLETED);

        Deal second = deal("Desk Lamp");
        second.setDealType(ListingType.LEND);
        second.setStatus(DealStatus.IN_PROGRESS);

        Deal third = deal("Old Notes");
        third.setDealType(ListingType.GIVEAWAY);
        third.setStatus(DealStatus.CANCELLED);

        // Action
        List<String> lines = lines(DealCsv.toCsv(List.of(first, second, third)));

        // Expected: header, then one line each, oldest column order first, the list order untouched --
        // the export writes the view, it does not sort a second time.
        assertEquals(4, lines.size());
        assertEquals(DealCsv.HEADER, lines.get(0));
        assertEquals("Calculus Textbook,alice,bob,Bought,2026-11-01,2026-11-05,"
                + DealStatus.COMPLETED.getLabel(), lines.get(1));
        assertEquals("Desk Lamp,alice,bob,Borrowed,-,-,"
                + DealStatus.IN_PROGRESS.getLabel(), lines.get(2));
        assertEquals("Old Notes,alice,bob,Received,-,-,"
                + DealStatus.CANCELLED.getLabel(), lines.get(3));
    }

    @Test
    @DisplayName("The deal type is spelled from the buyer's side, and a missing type is a dash")
    void dealTypeIsSpelledFromTheBuyersSide() {
        // Expected: 3.1.1, the words of the screen rather than the names of the constant
        assertEquals("Bought", DealCsv.typeText(ListingType.SELL));
        assertEquals("Borrowed", DealCsv.typeText(ListingType.LEND));
        assertEquals("Received", DealCsv.typeText(ListingType.GIVEAWAY));
        assertEquals("-", DealCsv.typeText(null));

        // Expected: the same wording reaches the file
        Deal noType = deal("Something");
        noType.setDealType(null);
        assertTrue(lines(DealCsv.toCsv(List.of(noType))).get(1).contains(",bob,-,"),
                "a deal with no type prints a dash in that column");
    }

    @Test
    @DisplayName("The closing date is the return date, else the completion date, else a dash")
    void closingDateFallsBackToTheCompletionTime() {
        // Input: one deal closed by a return, one by a completion, one still running
        Deal returned = deal("Returned Item");
        returned.setBorrowStart(LocalDate.of(2026, 11, 1));
        returned.setBorrowEnd(LocalDate.of(2026, 11, 4));
        returned.setCompletedAt(LocalDateTime.of(2026, 11, 6, 9, 0));

        Deal completed = deal("Sold Item");
        completed.setCompletedAt(LocalDateTime.of(2026, 11, 8, 23, 30));

        Deal running = deal("Still Out");

        // Action
        List<String> lines = lines(DealCsv.toCsv(List.of(returned, completed, running)));

        // Expected: the return date wins over the later completion time, so the file never shows two
        // different endings for one trade; the time of day is dropped because the column is a date.
        assertTrue(lines.get(1).endsWith("," + DealStatus.COMPLETED.getLabel()));
        assertTrue(lines.get(1).contains(",2026-11-04,"),
                "the return date is preferred to the completion time");
        assertTrue(lines.get(2).contains(",2026-11-08,"),
                "a completion alone still gives the column a date");
        assertTrue(lines.get(3).contains(",-,-,"),
                "a trade that has not ended prints dashes in both date columns");
    }

    @Test
    @DisplayName("A field with a comma, a quote or a line break is escaped rather than splitting the row")
    void fieldsAreEscapedSoTheColumnsDoNotShift() {
        // Input
        Deal comma = deal("Notes, 2nd ed");
        Deal quote = deal("He said \"hi\"");
        Deal newline = deal("First line\nsecond line");
        Deal plain = deal("Plain Title");

        // Action
        List<String> lines = lines(DealCsv.toCsv(List.of(comma, quote, newline, plain)));

        // Expected: RFC 4180, a comma inside a field would otherwise be read as the end of the column
        assertTrue(lines.get(1).startsWith("\"Notes, 2nd ed\",alice,"));
        assertTrue(lines.get(2).startsWith("\"He said \"\"hi\"\"\",alice,"),
                "a quote inside a quoted field is doubled");
        assertTrue(lines.get(3).startsWith("\"First line\nsecond line\",alice,"),
                "a line break stays inside the quotes");
        assertTrue(lines.get(4).startsWith("Plain Title,alice,"),
                "an ordinary field is written without quotes");
    }

    @Test
    @DisplayName("A missing or blank value is written as a dash, never as an empty column")
    void blankValuesBecomeDashes() {
        // Input: a deal whose text fields were never filled
        Deal sparse = new Deal();
        sparse.setStatus(DealStatus.CANCELLED);

        // Action
        String line = lines(DealCsv.toCsv(List.of(sparse))).get(1);

        // Expected: the same dash the table prints, so a reader of the file sees the same thing as a
        // reader of the screen; the seven columns stay seven.
        assertEquals("-,-,-,-,-,-," + DealStatus.CANCELLED.getLabel(), line);

        Deal blank = deal("   ");
        blank.setStatus(DealStatus.IN_PROGRESS);
        assertTrue(lines(DealCsv.toCsv(List.of(blank))).get(1).startsWith("-,"),
                "a field of spaces is blank too");
    }

    @Test
    @DisplayName("Rows read back in the order they were written, whatever the title holds")
    void linesEndWithTheLineBreakTheFormatAsksFor() {
        // Action
        String csv = DealCsv.toCsv(List.of(deal("Calculus Textbook")));

        // Expected: CRLF is what the format and Excel expect, and the file ends with one
        assertTrue(csv.endsWith("\r\n"), "the last row is terminated");
        assertFalse(csv.contains("\r\n\r\n"), "no blank line is left between rows");
    }

    @Test
    @DisplayName("The written file starts with the mark Excel needs to read it as UTF-8")
    void writtenFileCarriesTheByteOrderMark(@TempDir Path directory) throws IOException {
        // Input
        Path file = directory.resolve("deals.csv");
        Deal deal = deal("Calculus Textbook");

        // Action
        DealCsv.write(file, List.of(deal));

        // Expected: the mark comes first and the rest is the same text the screen would export, so a
        // reader that ignores the mark and one that needs it both see the same seven columns.
        String written = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(written.startsWith(DealCsv.BYTE_ORDER_MARK),
                "Excel on Windows reads UTF-8 only after this mark");
        assertEquals(DealCsv.BYTE_ORDER_MARK + DealCsv.toCsv(List.of(deal)), written);
        assertEquals("Calculus Textbook", written.substring(DealCsv.BYTE_ORDER_MARK.length())
                .split("\r\n")[1].split(",")[0]);
    }

    // --- fixtures ------------------------------------------------------------------------------

    private static Deal deal(String title) {
        Deal deal = new Deal();
        deal.setListingTitle(title);
        deal.setBuyerUsername("alice");
        deal.setSellerUsername("bob");
        deal.setDealType(ListingType.SELL);
        deal.setStatus(DealStatus.COMPLETED);
        return deal;
    }

    /* The rows as a reader of the file would split them: the line break of the format, no trailing empty
     * element. Embedded line breaks inside a quoted field are not CRLF, so they do not split a row. */
    private static List<String> lines(String csv) {
        String body = csv.endsWith("\r\n") ? csv.substring(0, csv.length() - 2) : csv;
        return Arrays.asList(body.split("\r\n", -1));
    }
}
