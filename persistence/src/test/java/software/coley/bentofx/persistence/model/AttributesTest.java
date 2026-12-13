package software.coley.bentofx.persistence.model;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests for {@link Attributes}.
 */
class AttributesTest {
	@Test
	void integralNumbersBecomeEqualLongs() {
		Attributes attributes = Attributes.builder()
				.put("byte", (byte) 7).put("short", (short) 7).put("int", 7).put("long", 7L)
				.build();
		assertThat(attributes.asMap().values()).allSatisfy(v -> assertThat(v).isEqualTo(7L).isInstanceOf(Long.class));
		assertThat(Attributes.builder().put("a", 7).build()).isEqualTo(Attributes.builder().put("a", 7L).build());
	}

	@Test
	void floatingPointNumbersBecomeDoublesAndStayDistinctFromLongs() {
		Attributes attributes = Attributes.builder().put("float", 1.5f).put("double", 2.5).put("whole", 1.0).build();
		assertThat(attributes.get("float")).isEqualTo(1.5).isInstanceOf(Double.class);
		assertThat(attributes.get("double")).isEqualTo(2.5).isInstanceOf(Double.class);
		assertThat(attributes.get("whole")).isInstanceOf(Double.class);
		assertThat(Attributes.builder().put("a", 1.0).build()).isNotEqualTo(Attributes.builder().put("a", 1).build());
	}

	@Test
	void normalizationReachesIntoNestedValues() {
		Attributes attributes = Attributes.builder()
				.put("list", List.of(1, List.of((short) 2)))
				.put("map", Map.of("inner", List.of(3)))
				.build();
		assertThat(attributes.get("list")).isEqualTo(List.of(1L, List.of(2L)));
		assertThat(attributes.get("map")).isEqualTo(Map.of("inner", List.of(3L)));
	}

	@Test
	void unsupportedValuesAreRejectedAtAnyDepth() {
		Attributes.Builder builder = Attributes.builder();
		assertThatThrownBy(() -> builder.put("x", new Object())).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> builder.put("x", null)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> builder.put("x", new java.math.BigDecimal("1.5"))).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> builder.put("x", Double.NaN)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> builder.put("x", Float.POSITIVE_INFINITY)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> builder.put("x", List.of(1, new Object()))).isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("x[1]");
		assertThatThrownBy(() -> builder.put("x", Map.of("k", Map.of("deep", new Object()))))
				.isInstanceOf(IllegalArgumentException.class).hasMessageContaining("x.k.deep");
		assertThatThrownBy(() -> builder.put("x", Map.of(1, "non-string key"))).isInstanceOf(IllegalArgumentException.class);
		List<Object> withNull = new ArrayList<>();
		withNull.add(null);
		assertThatThrownBy(() -> builder.put("x", withNull)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void changingTheSourceAfterwardsDoesNotChangeTheAttributes() {
		List<Object> list = new ArrayList<>(List.of("a"));
		Map<String, Object> map = new LinkedHashMap<>(Map.of("k", list));
		Attributes attributes = Attributes.of(map);
		list.add("b");
		map.put("other", 1);
		assertThat(attributes.asMap()).containsOnlyKeys("k");
		assertThat(attributes.get("k")).isEqualTo(List.of("a"));
	}

	@Test
	void builderCanBeReusedWithoutAffectingEarlierResults() {
		Attributes.Builder builder = Attributes.builder().put("a", 1);
		Attributes first = builder.build();
		Attributes second = builder.put("b", 2).build();
		assertThat(first.asMap()).containsOnlyKeys("a");
		assertThat(second.asMap()).containsOnlyKeys("a", "b");
	}

	@Test
	@SuppressWarnings("unchecked")
	void valuesCannotBeModifiedThroughTheAccessors() {
		Attributes attributes = Attributes.builder().put("list", List.of(1)).put("map", Map.of("k", 1)).build();
		assertThatThrownBy(() -> attributes.asMap().put("x", 1)).isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> ((List<Object>) attributes.get("list")).add(2)).isInstanceOf(UnsupportedOperationException.class);
		assertThatThrownBy(() -> ((Map<String, Object>) attributes.get("map")).put("x", 2)).isInstanceOf(UnsupportedOperationException.class);
	}

	@Test
	void equalityIgnoresOrderButIsDeep() {
		Attributes a = Attributes.builder().put("x", 1).put("y", List.of(Map.of("z", "v"))).build();
		Attributes b = Attributes.builder().put("y", List.of(Map.of("z", "v"))).put("x", 1L).build();
		assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
		assertThat(a).isNotEqualTo(Attributes.builder().put("x", 1).put("y", List.of(Map.of("z", "w"))).build());
		assertThat(Attributes.empty()).isEqualTo(Attributes.builder().build()).isEqualTo(Attributes.of(Map.of()));
	}

	@Test
	void entriesKeepTheOrderTheyWereAdded() {
		Attributes attributes = Attributes.builder().put("b", 1).put("a", 2).put("c", 3).build();
		assertThat(attributes.asMap().keySet()).containsExactly("b", "a", "c");
	}

	@Test
	void typedGettersCoerceNumbers() {
		Attributes attributes = Attributes.builder()
				.put("long", 5L).put("whole", 6.0).put("fraction", 6.5).put("big", Long.MAX_VALUE).put("neg", -3)
				.build();
		assertThat(attributes.getInt("long", -1)).isEqualTo(5);
		assertThat(attributes.getInt("whole", -1)).isEqualTo(6);
		assertThat(attributes.getLong("whole", -1)).isEqualTo(6L);
		assertThat(attributes.getInt("neg", -1)).isEqualTo(-3);
		assertThat(attributes.getDouble("long", -1)).isEqualTo(5.0);
		assertThat(attributes.getDouble("fraction", -1)).isEqualTo(6.5);
	}

	@Test
	void typedGettersGiveTheDefaultForMissingWrongTypedOrUnrepresentableValues() {
		Attributes attributes = Attributes.builder()
				.put("string", "s").put("bool", true).put("fraction", 6.5).put("big", Long.MAX_VALUE).put("huge", 1e300)
				.build();
		assertThat(attributes.getInt("missing", 9)).isEqualTo(9);
		assertThat(attributes.getInt("string", 9)).isEqualTo(9);
		assertThat(attributes.getInt("fraction", 9)).as("not a whole number").isEqualTo(9);
		assertThat(attributes.getInt("big", 9)).as("does not fit in an int").isEqualTo(9);
		assertThat(attributes.getLong("huge", 9)).as("does not fit in a long").isEqualTo(9L);
		assertThat(attributes.getLong("big", 9)).isEqualTo(Long.MAX_VALUE);
		assertThat(attributes.getString("bool", "d")).isEqualTo("d");
		assertThat(attributes.getString("string", "d")).isEqualTo("s");
		assertThat(attributes.getBoolean("string", false)).isFalse();
		assertThat(attributes.getBoolean("bool", false)).isTrue();
		assertThat(attributes.getDouble("string", 1.5)).isEqualTo(1.5);
	}
}
