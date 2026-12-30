// SPDX-License-Identifier: LicenseRef-MIAOKATZE-BSD-3-Clause-Additional-Terms
// See LICENSE in the project root for all seven terms.

package codegt.mui2.v7.modules;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Checklist Module 8: {@code AsyncFormController} & {@code StableSelectionList}.
 *
 * <p>
 * Extends V7 multiline forms & confirm modals with production-safe async receipt handling:
 * 1. {@link State#PENDING}: locks submit while awaiting server receipt so double-clicks cannot double-send.
 * 2. {@link State#ACCEPTED}: commits draft to committed snapshot and advances request token.
 * 3. {@link State#REJECTED}: preserves the user's edited draft intact and records rejection reason.
 * 4. {@link State#STALE_RECEIPT}: ignores expired/out-of-order receipt tokens without clobbering newer edits.
 * 5. {@link StableSelectionList}: preserves selected entry by business ID across sort, filter, and refresh.
 */
public final class AsyncFormController {

    public enum State {
        IDLE,
        PENDING,
        ACCEPTED,
        REJECTED,
        STALE_RECEIPT
    }

    public interface SubmitDispatcher {

        void dispatch(long requestToken, String draft);
    }

    private String committedValue;
    private String draftValue;
    private State state = State.IDLE;
    private String bannerMessage = "";
    private long nextToken = 1L;
    private long activeToken = 0L;
    private int submitCount = 0;
    private int blockedDuplicateCount = 0;
    private int staleIgnoredCount = 0;

    public AsyncFormController(String initialValue) {
        this.committedValue = initialValue == null ? "" : initialValue;
        this.draftValue = this.committedValue;
    }

    public String committedValue() {
        return committedValue;
    }

    public String draftValue() {
        return draftValue;
    }

    public State state() {
        return state;
    }

    public String bannerMessage() {
        return bannerMessage;
    }

    public long activeToken() {
        return activeToken;
    }

    public int submitCount() {
        return submitCount;
    }

    public int blockedDuplicateCount() {
        return blockedDuplicateCount;
    }

    public int staleIgnoredCount() {
        return staleIgnoredCount;
    }

    public boolean isPending() {
        return state == State.PENDING;
    }

    public boolean isDirty() {
        return !draftValue.equals(committedValue);
    }

    public void editDraft(String newDraft) {
        this.draftValue = newDraft == null ? "" : newDraft;
        if (state == State.ACCEPTED || state == State.REJECTED || state == State.STALE_RECEIPT) {
            state = State.IDLE;
        }
    }

    public void cancelToCommitted(String cancelMessage) {
        this.draftValue = this.committedValue;
        this.activeToken = 0L;
        this.state = State.IDLE;
        this.bannerMessage = cancelMessage == null ? "" : cancelMessage;
    }

    /**
     * Submits current draft asynchronously. Returns {@code -1} if already pending (prevents double-send)
     * or if local validation fails.
     */
    public long beginSubmit(Function<String, String> validator, SubmitDispatcher dispatcher, String pendingMessage) {
        if (state == State.PENDING) {
            blockedDuplicateCount++;
            return -1L;
        }
        if (validator != null) {
            String err = validator.apply(draftValue);
            if (err != null && !err.isEmpty()) {
                state = State.REJECTED;
                bannerMessage = err;
                return -1L;
            }
        }
        long token = nextToken++;
        activeToken = token;
        state = State.PENDING;
        submitCount++;
        bannerMessage = pendingMessage == null ? "Pending..." : pendingMessage;
        if (dispatcher != null) {
            dispatcher.dispatch(token, draftValue);
        }
        return token;
    }

    /** Handles server acceptance for {@code receiptToken}. Stale tokens are safely ignored. */
    public boolean onAcceptReceipt(long receiptToken, String serverValue, String message) {
        if (state != State.PENDING || receiptToken != activeToken) {
            staleIgnoredCount++;
            if (state != State.PENDING) {
                state = State.STALE_RECEIPT;
            }
            bannerMessage = "Stale receipt #" + receiptToken + " ignored / 已忽略过期回执";
            return false;
        }
        committedValue = serverValue == null ? draftValue : serverValue;
        draftValue = committedValue;
        state = State.ACCEPTED;
        bannerMessage = message == null ? "Accepted" : message;
        return true;
    }

    /** Handles server rejection for {@code receiptToken}. Always preserves the user's draft intact! */
    public boolean onRejectReceipt(long receiptToken, String reason) {
        if (state != State.PENDING || receiptToken != activeToken) {
            staleIgnoredCount++;
            if (state != State.PENDING) {
                state = State.STALE_RECEIPT;
            }
            bannerMessage = "Stale reject #" + receiptToken + " ignored / 已忽略过期回执";
            return false;
        }
        // Draft intentionally kept untouched so user can revise without retyping
        state = State.REJECTED;
        bannerMessage = reason == null ? "Rejected" : reason;
        return true;
    }

    /**
     * Business-ID-stable list model: sorting, filtering, or replacing source records keeps the
     * user's active selection pinned to the same logical business ID instead of raw row index.
     */
    public static final class StableSelectionList<T> {

        private final Function<T, String> idExtractor;
        private final List<T> source = new ArrayList<T>();
        private final List<T> visible = new ArrayList<T>();
        private Predicate<T> filter;
        private Comparator<T> sorter;
        private String selectedId;

        public StableSelectionList(Function<T, String> idExtractor) {
            this.idExtractor = idExtractor;
        }

        public void setItems(List<T> items) {
            source.clear();
            if (items != null) source.addAll(items);
            rebuild();
        }

        public void setFilter(Predicate<T> filter) {
            this.filter = filter;
            rebuild();
        }

        public void setSorter(Comparator<T> sorter) {
            this.sorter = sorter;
            rebuild();
        }

        public void selectById(String id) {
            this.selectedId = id;
        }

        public void selectIndex(int visibleIndex) {
            if (visibleIndex >= 0 && visibleIndex < visible.size()) {
                this.selectedId = idExtractor.apply(visible.get(visibleIndex));
            }
        }

        public String selectedId() {
            return selectedId;
        }

        public T selectedItem() {
            if (selectedId == null) return null;
            for (int i = 0; i < visible.size(); i++) {
                T item = visible.get(i);
                if (selectedId.equals(idExtractor.apply(item))) return item;
            }
            return null;
        }

        public int selectedVisibleIndex() {
            if (selectedId == null) return -1;
            for (int i = 0; i < visible.size(); i++) {
                if (selectedId.equals(idExtractor.apply(visible.get(i)))) return i;
            }
            return -1;
        }

        public List<T> visibleItems() {
            return Collections.unmodifiableList(visible);
        }

        private void rebuild() {
            visible.clear();
            for (int i = 0; i < source.size(); i++) {
                T item = source.get(i);
                if (filter == null || filter.test(item)) {
                    visible.add(item);
                }
            }
            if (sorter != null) {
                Collections.sort(visible, sorter);
            }
        }
    }
}
