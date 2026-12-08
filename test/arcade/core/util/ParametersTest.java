package arcade.core.util;

import java.security.InvalidParameterException;
import java.util.ArrayList;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import ec.util.MersenneTwisterFast;
import arcade.core.util.distributions.Distribution;
import arcade.core.util.distributions.NormalDistribution;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static arcade.core.ARCADETestUtilities.randomDoubleBetween;
import static arcade.core.ARCADETestUtilities.randomIntBetween;
import static arcade.core.ARCADETestUtilities.randomString;
import static arcade.core.util.MiniBox.TAG_SEPARATOR;

public class ParametersTest {
    private static final MersenneTwisterFast RANDOM = new MersenneTwisterFast();

    @Test
    public void constructor_noDistributionsNoParent_skipsDistributions() {
        MiniBox popParameters = new MiniBox();

        Parameters parameters = new Parameters(popParameters, null, RANDOM);

        assertTrue(parameters.distributions.isEmpty());
        assertSame(popParameters, parameters.popParameters);
    }

    @Test
    public void constructor_withDistributionsNoParent_usesPopulationDistributions() {
        MiniBox popParameters = spy(new MiniBox());

        String key = randomString();
        popParameters.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        Distribution distribution = mock(Distribution.class);
        doReturn(distribution).when(popParameters).getDistribution(key, RANDOM);

        Parameters parameters = new Parameters(popParameters, null, RANDOM);

        assertEquals(distribution, parameters.distributions.get(key));
        assertSame(popParameters, parameters.popParameters);
    }

    @Test
    public void constructor_noDistributionsWithParent_skipsDistributions() {
        MiniBox popParameters1 = new MiniBox();
        MiniBox popParameters2 = new MiniBox();

        Parameters cellParameters = new Parameters(popParameters1, null, RANDOM);

        Parameters parameters = new Parameters(popParameters2, cellParameters, RANDOM);

        assertTrue(parameters.distributions.isEmpty());
        assertSame(popParameters2, parameters.popParameters);
    }

    @Test
    public void constructor_withDistributionsWithParent_usesParentDistributions() {
        MiniBox popParameters1 = spy(new MiniBox());
        MiniBox popParameters2 = new MiniBox();

        String key = randomString();
        popParameters1.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        popParameters2.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "Y");
        Distribution distribution1 = mock(Distribution.class);
        Distribution distribution2 = mock(Distribution.class);
        doReturn(distribution1).when(popParameters1).getDistribution(key, RANDOM);
        doReturn(distribution2).when(distribution1).rebase(RANDOM);

        Parameters cellParameters = new Parameters(popParameters1, null, RANDOM);

        Parameters parameters = new Parameters(popParameters2, cellParameters, RANDOM);

        assertEquals(distribution2, parameters.distributions.get(key));
        assertSame(popParameters2, parameters.popParameters);
    }

    @Test
    public void constructor_withDistributionsWithParentDifferentKey_usesPopulationDistributions() {
        MiniBox popParameters1 = spy(new MiniBox());
        MiniBox popParameters2 = spy(new MiniBox());

        String key1 = randomString();
        String key2 = randomString();
        popParameters1.put("(DISTRIBUTION)" + TAG_SEPARATOR + key1, "X");
        popParameters2.put("(DISTRIBUTION)" + TAG_SEPARATOR + key2, "Y");
        Distribution distribution1 = mock(Distribution.class);
        Distribution distribution2 = mock(Distribution.class);
        doReturn(distribution1).when(popParameters1).getDistribution(key1, RANDOM);
        doReturn(distribution2).when(popParameters2).getDistribution(key2, RANDOM);

        Parameters cellParameters = new Parameters(popParameters1, null, RANDOM);

        Parameters parameters = new Parameters(popParameters2, cellParameters, RANDOM);

        assertFalse(parameters.distributions.containsKey(key1));
        assertEquals(distribution2, parameters.distributions.get(key2));
        assertSame(popParameters2, parameters.popParameters);
    }

    @Test
    public void getDouble_keyHasDistribution_returnsValue() {
        MiniBox box = new MiniBox();
        String key = randomString();

        double value = randomDoubleBetween(0, 100);
        Distribution distribution = mock(Distribution.class);
        doReturn(value).when(distribution).getDoubleValue();

        Parameters parameters = new Parameters(box, null, RANDOM);
        parameters.distributions.put(key, distribution);

        assertEquals(value, parameters.getDouble(key));
    }

    @Test
    public void getDouble_keyDoesNotHaveDistribution_returnsValue() {
        MiniBox box = new MiniBox();
        String key = randomString();

        double value = randomDoubleBetween(0, 100);
        box.put(key, value);

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertEquals(value, parameters.getDouble(key));
    }

    @Test
    public void getDouble_keyDoesNotExist_throwsException() {
        MiniBox box = new MiniBox();
        String key = randomString();

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertThrows(InvalidParameterException.class, () -> parameters.getDouble(key));
    }

    @Test
    public void getInt_keyHasDistribution_returnsValue() {
        MiniBox box = new MiniBox();
        String key = randomString();

        int value = randomIntBetween(0, 100);
        Distribution distribution = mock(Distribution.class);
        doReturn(value).when(distribution).getIntValue();

        Parameters parameters = new Parameters(box, null, RANDOM);
        parameters.distributions.put(key, distribution);

        assertEquals(value, parameters.getInt(key));
    }

    @Test
    public void getInt_keyDoesNotHaveDistribution_returnsValue() {
        MiniBox box = new MiniBox();
        String key = randomString();

        int value = randomIntBetween(0, 100);
        box.put(key, value);

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertEquals(value, parameters.getInt(key));
    }

    @Test
    public void getInt_keyDoesNotExist_throwsException() {
        MiniBox box = new MiniBox();
        String key = randomString();

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertThrows(InvalidParameterException.class, () -> parameters.getInt(key));
    }

    @Test
    public void getString_keyExists_returnsValue() {
        MiniBox box = new MiniBox();
        String key = randomString();
        String value = randomString();
        box.put(key, value);

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertEquals(value, parameters.getString(key));
    }

    @Test
    public void getString_keyDoesNotExist_throwsException() {
        MiniBox box = new MiniBox();
        String key = randomString();

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertThrows(InvalidParameterException.class, () -> parameters.getString(key));
    }

    @Test
    public void getDistribution_keyHasDistribution_returnsDistribution() {
        MiniBox box = new MiniBox();
        String key = randomString();

        Distribution distribution = mock(Distribution.class);
        Parameters parameters = new Parameters(box, null, RANDOM);
        parameters.distributions.put(key, distribution);

        assertSame(distribution, parameters.getDistribution(key));
    }

    @Test
    public void getDistribution_keyDoesNotExist_throwsException() {
        MiniBox box = new MiniBox();
        String key = randomString();

        Parameters parameters = new Parameters(box, null, RANDOM);

        assertThrows(InvalidParameterException.class, () -> parameters.getDouble(key));
    }

    @Test
    public void filter_invalidCode_returnsEmpty() {
        MiniBox box = new MiniBox();
        String code = randomString();
        String key = randomString();
        String value = randomString();
        box.put(key, value);

        Parameters parameters = new Parameters(box, null, RANDOM);

        MiniBox filtered = parameters.filter(code);
        assertEquals(new ArrayList<>(), filtered.keys);
        assertEquals(new HashMap<>(), filtered.contents);
    }

    @Test
    public void filter_validCode_returnsFiltered() {
        MiniBox box = new MiniBox();
        String code = randomString();
        String key1 = randomString();
        String key2 = randomString();
        String key3 = randomString();
        String value1 = randomString();
        String value2 = randomString();
        String value3 = randomString();

        box.put(key1, value1);
        box.put(code + TAG_SEPARATOR + key2, value2);
        box.put(code + TAG_SEPARATOR + key3, value3);

        ArrayList<String> filteredKeys = new ArrayList<>();
        filteredKeys.add(key2);
        filteredKeys.add(key3);

        HashMap<String, String> filteredMap = new HashMap<>();
        filteredMap.put(key2, value2);
        filteredMap.put(key3, value3);

        Parameters parameters = new Parameters(box, null, RANDOM);

        MiniBox filtered = parameters.filter(code);
        assertEquals(filteredKeys, filtered.keys);
        assertEquals(filteredMap, filtered.contents);
    }

    @Test
    public void filter_multipleCodes_returnsFiltered() {
        MiniBox box = new MiniBox();
        String code1 = randomString();
        String code2 = randomString();
        String key1 = randomString();
        String key2 = randomString();
        String key3 = randomString();
        String value1 = randomString();
        String value2 = randomString();
        String value3 = randomString();

        box.put(key1, value1);
        box.put(code1 + TAG_SEPARATOR + key2, value2);
        box.put(code2 + TAG_SEPARATOR + key3, value3);

        ArrayList<String> filteredKeys = new ArrayList<>();
        filteredKeys.add(key3);

        HashMap<String, String> filteredMap = new HashMap<>();
        filteredMap.put(key3, value3);

        Parameters parameters = new Parameters(box, null, RANDOM);

        MiniBox filtered = parameters.filter(code2);
        assertEquals(filteredKeys, filtered.keys);
        assertEquals(filteredMap, filtered.contents);
    }

    @Test
    public void compare_sameParametersSameDistributions_returnsTrue() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value = randomString();

        boxA.put(key, value);
        boxB.put(key, value);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));

        assertTrue(parametersA.compare(parametersB));
        assertTrue(parametersB.compare(parametersA));
    }

    @Test
    public void compare_sameParametersDifferentDistributionContents_returnsFalse() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value = randomString();

        boxA.put(key, value);
        boxB.put(key, value);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM", new NormalDistribution(3, 2, RANDOM));

        assertFalse(parametersA.compare(parametersB));
        assertFalse(parametersB.compare(parametersA));
    }

    @Test
    public void compare_sameParametersDifferentDistributionsKeys_returnsFalse() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value = randomString();

        boxA.put(key, value);
        boxB.put(key, value);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM_A", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM_A", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM_B", new NormalDistribution(5, 3, RANDOM));

        assertFalse(parametersA.compare(parametersB));
        assertFalse(parametersB.compare(parametersA));
    }

    @Test
    public void compare_differentParametersSameDistributions_returnsFalse() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value1 = randomString();
        String value2 = randomString();

        boxA.put(key, value1);
        boxB.put(key, value2);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));

        assertFalse(parametersA.compare(parametersB));
        assertFalse(parametersB.compare(parametersA));
    }

    @Test
    public void compare_differentParametersDifferentDistributionContents_returnsFalse() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value1 = randomString();
        String value2 = randomString();

        boxA.put(key, value1);
        boxB.put(key, value2);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM", new NormalDistribution(3, 2, RANDOM));

        assertFalse(parametersA.compare(parametersB));
        assertFalse(parametersB.compare(parametersA));
    }

    @Test
    public void compare_differentParametersDifferentDistributionKeys_returnsFalse() {
        MiniBox boxA = new MiniBox();
        MiniBox boxB = new MiniBox();

        String key = randomString();
        String value1 = randomString();
        String value2 = randomString();

        boxA.put(key, value1);
        boxB.put(key, value2);

        Parameters parametersA = new Parameters(boxA, null, RANDOM);
        Parameters parametersB = new Parameters(boxB, null, RANDOM);

        parametersA.distributions.put("PARAM_A", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM_A", new NormalDistribution(5, 3, RANDOM));
        parametersB.distributions.put("PARAM_B", new NormalDistribution(5, 3, RANDOM));

        assertFalse(parametersA.compare(parametersB));
        assertFalse(parametersB.compare(parametersA));
    }

    private static MiniBox normalBox(String key, double mu, double sigma) {
        MiniBox box = new MiniBox();
        box.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "NORMAL");
        box.put(key + "_MU", mu);
        box.put(key + "_SIGMA", sigma);
        return box;
    }

    @Test
    public void lazy_constructor_buildsNoDistributions() {
        MiniBox popParameters = spy(new MiniBox());
        String key = randomString();
        popParameters.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");

        Parameters parameters = Parameters.lazy(popParameters, null, RANDOM);

        assertTrue(parameters.distributions.isEmpty());
        verify(popParameters, never()).getDistribution(any(), any());
        assertSame(popParameters, parameters.popParameters);
    }

    @Test
    public void lazy_unusedDistribution_doesNotDrawRandomNumbers() {
        long seed = randomIntBetween(1, 1000);
        MersenneTwisterFast randomA = new MersenneTwisterFast(seed);
        MersenneTwisterFast randomB = new MersenneTwisterFast(seed);

        Parameters.lazy(normalBox("KEY", 5, 1), null, randomA);

        assertEquals(randomB.nextDouble(), randomA.nextDouble());
    }

    @Test
    public void lazy_getDouble_buildsDistributionOnFirstUseOnly() {
        MiniBox popParameters = spy(new MiniBox());
        String key = randomString();
        popParameters.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        double value = randomDoubleBetween(0, 100);
        Distribution distribution = mock(Distribution.class);
        doReturn(value).when(distribution).getDoubleValue();
        doReturn(distribution).when(popParameters).getDistribution(key, RANDOM);

        Parameters parameters = Parameters.lazy(popParameters, null, RANDOM);

        assertEquals(value, parameters.getDouble(key));

        parameters.getDouble(key);
        verify(popParameters, times(1)).getDistribution(key, RANDOM);
    }

    @Test
    public void lazy_getIntAndGetDistribution_buildDistribution() {
        MiniBox popParameters = spy(new MiniBox());
        String key = randomString();
        popParameters.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        int value = randomIntBetween(0, 100);
        Distribution distribution = mock(Distribution.class);
        doReturn(value).when(distribution).getIntValue();
        doReturn(distribution).when(popParameters).getDistribution(key, RANDOM);

        Parameters parameters = Parameters.lazy(popParameters, null, RANDOM);

        assertEquals(value, parameters.getInt(key));
        assertSame(distribution, parameters.getDistribution(key));
        verify(popParameters, times(1)).getDistribution(key, RANDOM);
    }

    @Test
    public void lazy_withBuiltParent_rebasesParentDistributionOnRead() {
        MiniBox popParameters1 = spy(new MiniBox());
        MiniBox popParameters2 = spy(new MiniBox());
        String key = randomString();
        popParameters1.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        popParameters2.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "Y");
        Distribution distribution1 = mock(Distribution.class);
        Distribution distribution2 = mock(Distribution.class);
        doReturn(distribution1).when(popParameters1).getDistribution(key, RANDOM);
        doReturn(distribution2).when(distribution1).rebase(RANDOM);

        Parameters cellParameters = new Parameters(popParameters1, null, RANDOM);
        Parameters parameters = Parameters.lazy(popParameters2, cellParameters, RANDOM);

        verify(distribution1, never()).rebase(any());
        assertSame(distribution2, parameters.getDistribution(key));
        verify(popParameters2, never()).getDistribution(any(), any());
    }

    @Test
    public void lazy_withUnbuiltLazyParent_buildsParentThenRebases() {
        MiniBox popParameters1 = spy(new MiniBox());
        MiniBox popParameters2 = new MiniBox();
        String key = randomString();
        popParameters1.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "X");
        popParameters2.put("(DISTRIBUTION)" + TAG_SEPARATOR + key, "Y");
        Distribution distribution1 = mock(Distribution.class);
        Distribution distribution2 = mock(Distribution.class);
        doReturn(distribution1).when(popParameters1).getDistribution(key, RANDOM);
        doReturn(distribution2).when(distribution1).rebase(RANDOM);

        Parameters cellParameters = Parameters.lazy(popParameters1, null, RANDOM);
        Parameters parameters = Parameters.lazy(popParameters2, cellParameters, RANDOM);

        assertSame(distribution2, parameters.getDistribution(key));
        assertSame(distribution1, cellParameters.distributions.get(key));
    }

    @Test
    public void lazy_withParentDifferentKey_usesPopulationDistribution() {
        MiniBox popParameters1 = new MiniBox();
        MiniBox popParameters2 = spy(new MiniBox());
        String key1 = randomString();
        String key2 = randomString();
        popParameters1.put("(DISTRIBUTION)" + TAG_SEPARATOR + key1, "X");
        popParameters2.put("(DISTRIBUTION)" + TAG_SEPARATOR + key2, "Y");
        Distribution distribution2 = mock(Distribution.class);
        doReturn(distribution2).when(popParameters2).getDistribution(key2, RANDOM);

        Parameters cellParameters = Parameters.lazy(popParameters1, null, RANDOM);
        Parameters parameters = Parameters.lazy(popParameters2, cellParameters, RANDOM);

        assertSame(distribution2, parameters.getDistribution(key2));
        assertFalse(parameters.distributions.containsKey(key1));
    }

    @Test
    public void lazy_plainKey_returnsPopulationValueWithoutDrawing() {
        long seed = randomIntBetween(1, 1000);
        MersenneTwisterFast randomA = new MersenneTwisterFast(seed);
        MersenneTwisterFast randomB = new MersenneTwisterFast(seed);
        MiniBox box = normalBox("KEY", 5, 1);
        box.put("PLAIN", 3.0);

        Parameters parameters = Parameters.lazy(box, null, randomA);

        assertEquals(3.0, parameters.getDouble("PLAIN"));
        assertEquals(randomB.nextDouble(), randomA.nextDouble());
    }

    @Test
    public void lazy_ranInBoxOrder_matchesEagerValues() {
        long seed = randomIntBetween(1, 1000);
        MiniBox box = normalBox("KEY_A", 5, 1);
        box.put("(DISTRIBUTION)" + TAG_SEPARATOR + "KEY_B", "NORMAL");
        box.put("KEY_B_MU", 10.0);
        box.put("KEY_B_SIGMA", 2.0);

        Parameters eagerParent = new Parameters(box, null, new MersenneTwisterFast(seed));
        Parameters eager = new Parameters(box, eagerParent, new MersenneTwisterFast(seed + 1));

        Parameters lazyParent = Parameters.lazy(box, null, new MersenneTwisterFast(seed));
        lazyParent.getDouble("KEY_A");
        lazyParent.getDouble("KEY_B");
        Parameters lazy = Parameters.lazy(box, lazyParent, new MersenneTwisterFast(seed + 1));

        assertEquals(eager.getDouble("KEY_A"), lazy.getDouble("KEY_A"));
        assertEquals(eager.getDouble("KEY_B"), lazy.getDouble("KEY_B"));
    }
}
