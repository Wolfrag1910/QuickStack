package com.quickstack.model;

import java.util.UUID;

public final class TerminalSession {

    private final UUID stationId;
    private BlockKey terminalLocation;
    private int page;
    private SortMode sortMode;
    private CategoryFilter categoryFilter;
    private String searchQuery;

    public TerminalSession(UUID stationId, BlockKey terminalLocation, SortMode defaultSort) {
        this.stationId = stationId;
        this.terminalLocation = terminalLocation;
        this.page = 0;
        this.sortMode = (defaultSort != null) ? defaultSort : SortMode.COUNT_DESC;
        this.categoryFilter = CategoryFilter.ALL;
        this.searchQuery = "";
    }

    public UUID getStationId() {
        return stationId;
    }

    public BlockKey getTerminalLocation() {
        return terminalLocation;
    }

    public void setTerminalLocation(BlockKey terminalLocation) {
        this.terminalLocation = terminalLocation;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = Math.max(0, page);
    }

    public SortMode getSortMode() {
        return sortMode;
    }

    public void setSortMode(SortMode sortMode) {
        this.sortMode = (sortMode != null) ? sortMode : SortMode.COUNT_DESC;
    }

    public CategoryFilter getCategoryFilter() {
        return categoryFilter;
    }

    public void setCategoryFilter(CategoryFilter categoryFilter) {
        this.categoryFilter = (categoryFilter != null) ? categoryFilter : CategoryFilter.ALL;
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String searchQuery) {
        this.searchQuery = (searchQuery == null) ? "" : searchQuery.trim();
    }

    public boolean hasSearchQuery() {
        return !searchQuery.isEmpty();
    }
}
