package com.hkust.marketplace.ui;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.ObservableList;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * A table described by its columns instead of by its rows (2.3.4).
 *
 * <p>The class exists because a screen that fills a {@code TableView} row by row ends up with two
 * things the rest of the code cannot follow: a row whose fields are read by index, and one
 * {@code setCellValueFactory} lambda per column written inline. Describing a column as a heading
 * plus a function from the row object to the text it shows keeps both out of the controller, and
 * the same description works for any row type the screen holds.
 *
 * <p>Rows are supplied as an {@code ObservableList} and only referenced, never copied: a screen
 * that filters or reloads calls {@code setAll} on that list, so a table built once keeps its scroll
 * position and its selected row. The class holds no state beyond the columns it was told about, and
 * {@link #build()} returns a new table each time it is called.
 *
 * @param <T> the row type of the screen that owns the table
 */
public final class AdminTableModel<T> {

    private final ObservableList<T> rows;
    private final List<TableColumn<T, String>> columns = new ArrayList<>();

    private AdminTableModel(ObservableList<T> rows) {
        this.rows = rows;
    }

    /**
     * Starts a description over the rows the table will show.
     *
     * @param rows the list the table reads; kept by reference, so later changes to it appear on the
     *             table without rebuilding it
     * @return a description with no columns yet
     * @throws IllegalArgumentException if {@code rows} is null
     */
    public static <T> AdminTableModel<T> of(ObservableList<T> rows) {
        if (rows == null) {
            throw new IllegalArgumentException("rows must be an ObservableList");
        }
        return new AdminTableModel<>(rows);
    }

    /**
     * Adds one text column.
     *
     * <p>The text of a cell is what {@code value} returns for that row, asked for on every refresh.
     * Returning {@code null} leaves the cell blank, which is how a missing field is shown rather
     * than by a placeholder written into the data.
     *
     * @param heading column title, shown in the header row
     * @param width   preferred width in pixels; the resize policy of the table may override it when
     *                the window is too narrow
     * @param value   reads the text of one cell from its row
     * @return this description, so columns can be chained
     */
    public AdminTableModel<T> column(String heading, double width, Function<T, String> value) {
        TableColumn<T, String> column = new TableColumn<>(heading);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        column.setPrefWidth(width);
        columns.add(column);
        return this;
    }

    /**
     * Builds the table this description stands for.
     *
     * <p>The columns are as many as were added, in that order, and the last one takes the slack of
     * a resized window. The placeholder is an empty label because every screen in this project
     * writes its own wording for an empty result next to the table; a table that falls back to the
     * default "No content in table" would print a second, conflicting sentence.
     *
     * @return a table over the rows of {@link #of}, ready to be placed on a screen
     * @throws IllegalStateException if no column was added, since such a table shows nothing
     */
    public TableView<T> build() {
        if (columns.isEmpty()) {
            throw new IllegalStateException("a table needs at least one column");
        }
        TableView<T> table = new TableView<>(rows);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(""));
        table.getColumns().addAll(columns);
        return table;
    }
}
