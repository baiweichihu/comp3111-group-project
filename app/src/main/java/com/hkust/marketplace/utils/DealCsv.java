package com.hkust.marketplace.utils;

import com.hkust.marketplace.models.Deal;
import com.hkust.marketplace.models.ListingType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

/**
 * The deal record as a CSV file (3.5.7).
 *
 * <p>What the export writes is what the screen shows: the same seven columns in the same order as the
 * All Deals table of 3.5.2, and the same wording for a deal type, so a file and a screenshot taken of
 * one filtered view cannot disagree. Both the sort order and the filter belong to the caller — this
 * class is handed the rows that are on the screen and writes them in that order.
 *
 * <p>It holds no JavaFX type on purpose: the CSV is what makes the export testable without opening a
 * window, and 9.5.10 keeps the screens the only place that knows about dialogs. Choosing a path,
 * catching the failure and telling the user about it stay in the controller.
 *
 * <p>A trade that stores no price, no start date or no closing date prints a dash in that column, the
 * same as on the screen, rather than an empty field: the file is a copy of the view, not a second
 * interpretation of the data.
 */
public final class DealCsv {

    /** The header row of the file, in the order of the columns of the table. */
    public static final String HEADER =
            "Item Title,Buyer,Seller,Deal Type,Start Date,Return / Complete,Status";

    /**
     * Excel on Windows reads a UTF-8 file without this mark as the local code page, which turns a
     * Chinese title into rubbish. Other readers ignore it.
     */
    public static final String BYTE_ORDER_MARK = "\uFEFF";

    /* RFC 4180 asks for CRLF, and it is what Excel writes and expects. */
    private static final String LINE_END = "\r\n";

    private DealCsv() {
    }

    /**
     * The whole file as text, header included, without the byte order mark.
     *
     * @param deals the rows to write, in the order they are shown; may be null or empty
     * @return the file contents, ending with a line break
     */
    public static String toCsv(List<Deal> deals) {
        StringBuilder csv = new StringBuilder(HEADER).append(LINE_END);
        if (deals == null) {
            return csv.toString();
        }
        for (Deal deal : deals) {
            if (deal == null) {
                continue;
            }
            csv.append(quote(deal.getListingTitle())).append(',')
                    .append(quote(deal.getBuyerUsername())).append(',')
                    .append(quote(deal.getSellerUsername())).append(',')
                    .append(quote(typeText(deal.getDealType()))).append(',')
                    .append(quote(dateText(deal.getBorrowStart()))).append(',')
                    .append(quote(closeDateText(deal))).append(',')
                    .append(quote(deal.getStatusDisplay()))
                    .append(LINE_END);
        }
        return csv.toString();
    }

    /**
     * Writes the rows to a file as UTF-8 with the byte order mark.
     *
     * <p>The caller owns the path: it comes from a file chooser, so a failure here is an I/O failure
     * to be reported rather than a refusal of the data.
     *
     * @param file  the file to write, replaced when it exists
     * @param deals the rows to write
     * @throws IOException when the file cannot be written
     */
    public static void write(Path file, List<Deal> deals) throws IOException {
        Files.writeString(file, BYTE_ORDER_MARK + toCsv(deals), StandardCharsets.UTF_8);
    }

    /**
     * The wording of the deal type, from the buyer's side (UC-A3 3.1.1).
     *
     * <p>This is the one place that decides it, so that the Deal Type column and the file never spell
     * the same kind of trade differently.
     *
     * @param type the kind of trade, may be null
     * @return Bought, Borrowed or Received, or a dash when there is no type
     */
    public static String typeText(ListingType type) {
        if (type == null) {
            return "-";
        }
        return switch (type) {
            case SELL -> "Bought";
            case LEND -> "Borrowed";
            case GIVEAWAY -> "Received";
        };
    }

    /* The closing date of a trade: the return date when there is one, otherwise the day it completed,
     * and a dash when neither is stored (3.5.2). */
    private static String closeDateText(Deal deal) {
        if (deal.getBorrowEnd() != null) {
            return deal.getBorrowEnd().toString();
        }
        if (deal.getCompletedAt() != null) {
            return deal.getCompletedAt().toLocalDate().toString();
        }
        return "-";
    }

    /* The screen prints the bare calendar day; the time of day of a start date means nothing here. */
    private static String dateText(LocalDate date) {
        return date == null ? "-" : date.toString();
    }

    /* A field that holds a comma, a quote or a line break is wrapped in quotes and its own quotes are
     * doubled; anything else is written as it stands. Without this, a title such as "Notes, 2nd ed"
     * would shift every following column by one. */
    private static String quote(String value) {
        if (value == null || value.isBlank()) {
            return "-";
        }
        if (value.indexOf(',') < 0 && value.indexOf('"') < 0
                && value.indexOf('\n') < 0 && value.indexOf('\r') < 0) {
            return value;
        }
        return '"' + value.replace("\"", "\"\"") + '"';
    }
}
