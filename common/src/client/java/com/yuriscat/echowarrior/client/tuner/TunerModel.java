package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.network.TunerPackets.Edit;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.yuriscat.echowarrior.config.TunerSchema.*;

/** The editable draft stays private to this screen until acknowledged by the server. */
final class TunerModel {
	// Only immutable snapshots escape the draft. An absent independent key follows the shared value.
	private final ArrayDeque<Map<Key, Double>> history = new ArrayDeque<>();
	private Map<Key, Double> draft = Map.of();
	private Map<Key, Double> baseline = Map.of();
	private List<Key> changes = List.of();
	private long revision;

	Map<Key, Double> draft() { return draft; }
	Map<Key, Double> baseline() { return baseline; }
	long revision() { return revision; }
	List<Key> changes() { return changes; }
	boolean canUndo() { return !history.isEmpty(); }

	static List<Key> diff(Map<Key, Double> before, Map<Key, Double> after) {
		return KEYS.stream().filter(k -> !java.util.Objects.equals(before.get(k), after.get(k))).toList();
	}

	static Map<Key, Double> decode(Map<String, Double> values) {
		var result = new HashMap<Key, Double>();
		TunerSchema.normalize(values).forEach((id, number) -> result.put(TunerSchema.key(id), number));
		return Map.copyOf(result);
	}

	static Map<String, Double> encode(Map<Key, Double> values) {
		var result = new HashMap<String, Double>();
		values.forEach((k, value) -> result.put(k.name(), value));
		return Map.copyOf(result);
	}

	List<Edit> edits() {
		return changes.stream().map(k -> new Edit(k.name(), !draft.containsKey(k), draft.getOrDefault(k, 0.0))).toList();
	}

	// A remote edit changes the baseline. Keep exactly the local edits, including explicit resets.
	void accept(long revision, Map<String, Double> values, boolean saved) {
		var next = decode(values);
		var merged = new HashMap<>(next);
		if (!saved) for (var k : changes) {
			if (draft.containsKey(k)) merged.put(k, draft.get(k));
			else merged.remove(k);
		}
		this.revision = revision;
		baseline = next;
		draft = Map.copyOf(merged);
		changes = diff(baseline, draft);
		history.clear();
	}

	private void replace(Map<Key, Double> values, boolean remember) {
		if (values.equals(draft)) return;
		if (remember) {
			if (history.size() == 100) history.removeFirst();
			history.addLast(draft);
		}
		draft = Map.copyOf(values);
		changes = diff(baseline, draft);
	}

	void set(Key k, double value, boolean remember) {
		Field f = k.field();
		if (!Double.isFinite(value)) return;
		double n = f.clamp(f.integer() ? Math.round(value) : value);
		var next = new HashMap<>(draft);
		if (k.hero() == ALL && n == f.start()) next.remove(k);
		else next.put(k, n);
		replace(next, remember);
	}

	void reset(List<Key> selection) {
		var next = new HashMap<>(draft);
		selection.forEach(next::remove);
		replace(next, true);
	}

	void resetAll() { replace(Map.of(), true); }
	void undo() { if (canUndo()) replace(history.removeLast(), false); }
	void loadDraft(Map<Key, Double> imported) { replace(imported, true); }
	void discard() { replace(baseline, false); history.clear(); }
}
