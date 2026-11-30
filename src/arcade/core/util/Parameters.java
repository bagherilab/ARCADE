package arcade.core.util;

import java.security.InvalidParameterException;
import java.util.HashMap;
import java.util.HashSet;
import ec.util.MersenneTwisterFast;
import arcade.core.util.distributions.Distribution;

/**
 * Container for parameters and parameter distributions.
 *
 * <p>{@code Parameters} objects contain a {@link MiniBox} of population parameters along with
 * parameter distributions. Utility methods are provided to return parameters as specific types.
 *
 * <p>Distributions are built either eagerly (constructor: every distribution parameter is built,
 * and draws from the random number generator, when the instance is created) or lazily ({@link
 * #lazy}: each distribution is built on first read). {@code potts} cells use lazy parameters;
 * {@code patch} cells use eager parameters. To switch a model to lazy parameters, replace {@code
 * new Parameters(...)} with {@code Parameters.lazy(...)} where its cells are created (for {@code
 * patch}: {@code PatchCellFactory} and {@code PatchCellContainer}). This changes that model's exact
 * outputs for a given seed once, because draws move from cell creation to first read.
 */
public class Parameters {
    /** Population parameters. */
    final MiniBox popParameters;

    /** Map of parameter names to distributions. */
    final HashMap<String, Distribution> distributions;

    /**
     * Parent parameters to rebase from, for distributions not yet built ({@code null} if eager).
     */
    final HashMap<String, Parameters> pendingParents;

    /** Random number generator for building distributions on first read ({@code null} if eager). */
    final MersenneTwisterFast random;

    /**
     * Creates a cell {@code Parameters} instance.
     *
     * <p>Parameters with distributions are tagged as {@code DISTRIBUTION} in the population
     * parameters dictionary. Each of these parameters are converted to a {@link Distribution}
     * instance. If a parent cell parameters is passed, the parent parameter distributions are used
     * to generate the {@link Distribution} instance instead.
     *
     * @param popParameters the cell population parameters
     * @param cellParameters the parent cell parameters
     * @param random the random number generator
     */
    public Parameters(
            MiniBox popParameters, Parameters cellParameters, MersenneTwisterFast random) {
        this.popParameters = popParameters;
        distributions = new HashMap<>();
        this.pendingParents = null;
        this.random = null;

        MiniBox distributionsBox = popParameters.filter("(DISTRIBUTION)");
        for (String key : distributionsBox.getKeys()) {
            Distribution distribution;

            if (cellParameters != null && cellParameters.distributions.containsKey(key)) {
                distribution = cellParameters.distributions.get(key).rebase(random);
            } else {
                distribution = popParameters.getDistribution(key, random);
            }

            distributions.put(key, distribution);
        }
    }

    /**
     * Creates a cell {@code Parameters} instance that builds distributions lazily.
     *
     * <p>No {@link Distribution} is built, and no random number is drawn, until a parameter is
     * first read with {@link #getDouble}, {@link #getInt}, or {@link #getDistribution}. A
     * distribution parameter that is never read never touches the random number generator, so
     * adding distribution-valued defaults does not change simulations that do not use them.
     *
     * <p>If a parent cell parameters is passed and has a distribution for a key, the parent is kept
     * for that key. On first read, the parent's distribution is built (if it is not already) and
     * rebased, so the cell gets the same values as in eager mode. Only the timing of the draws
     * changes.
     *
     * @param popParameters the cell population parameters
     * @param cellParameters the parent cell parameters
     * @param random the random number generator
     * @return the lazy parameters instance
     */
    public static Parameters lazy(
            MiniBox popParameters, Parameters cellParameters, MersenneTwisterFast random) {
        HashMap<String, Parameters> pendingParents = new HashMap<>();

        if (cellParameters != null) {
            for (String key : popParameters.filter("(DISTRIBUTION)").getKeys()) {
                if (cellParameters.hasDistribution(key)) {
                    pendingParents.put(key, cellParameters);
                }
            }
        }

        return new Parameters(popParameters, random, pendingParents);
    }

    /**
     * Creates a lazy cell {@code Parameters} instance (see {@link #lazy}).
     *
     * @param popParameters the cell population parameters
     * @param random the random number generator
     * @param pendingParents the parent parameters for each inherited distribution key
     */
    private Parameters(
            MiniBox popParameters,
            MersenneTwisterFast random,
            HashMap<String, Parameters> pendingParents) {
        this.popParameters = popParameters;
        this.distributions = new HashMap<>();
        this.pendingParents = pendingParents;
        this.random = random;
    }

    /**
     * Checks if the given key is a distribution parameter (built or not yet built).
     *
     * @param key the parameter key
     * @return {@code true} if the key has a distribution, {@code false} otherwise
     */
    boolean hasDistribution(String key) {
        return distributions.containsKey(key)
                || (random != null
                        && popParameters.contains("(DISTRIBUTION)" + MiniBox.TAG_SEPARATOR + key));
    }

    /**
     * Builds the distribution for the given key, if lazy and not yet built.
     *
     * @param key the parameter key
     */
    private void build(String key) {
        if (random == null || distributions.containsKey(key) || !hasDistribution(key)) {
            return;
        }

        Distribution distribution;
        Parameters parent = pendingParents.remove(key);

        if (parent != null) {
            parent.build(key);
            distribution = parent.distributions.get(key).rebase(random);
        } else {
            distribution = popParameters.getDistribution(key, random);
        }

        distributions.put(key, distribution);
    }

    /**
     * Gets the parameter value as a double.
     *
     * <p>The parameter value is pulled from the distribution object, if it exists. Otherwise, the
     * parameter is pulled from the population parameter dictionary.
     *
     * @param key the parameter key
     * @return the parameter value as a double
     */
    public double getDouble(String key) {
        build(key);
        if (distributions.containsKey(key)) {
            return distributions.get(key).getDoubleValue();
        } else if (popParameters.contains(key)) {
            return popParameters.getDouble(key);
        } else {
            throw new InvalidParameterException();
        }
    }

    /**
     * Gets the parameter value as an integer.
     *
     * <p>The parameter value is pulled from the distribution object, if it exists. Otherwise, the
     * parameter is pulled from the population parameter dictionary.
     *
     * @param key the parameter key
     * @return the parameter value as an integer
     */
    public int getInt(String key) {
        build(key);
        if (distributions.containsKey(key)) {
            return distributions.get(key).getIntValue();
        } else if (popParameters.contains(key)) {
            return popParameters.getInt(key);
        } else {
            throw new InvalidParameterException();
        }
    }

    /**
     * Gets the parameter value as a string.
     *
     * @param key the parameter key
     * @return the parameter value as a string
     */
    public String getString(String key) {
        if (popParameters.contains(key)) {
            return popParameters.get(key);
        } else {
            throw new InvalidParameterException();
        }
    }

    /**
     * Gets the parameter value as a distribution, if it exists.
     *
     * @param key the parameter key
     * @return the parameter value as a distribution
     */
    public Distribution getDistribution(String key) {
        build(key);
        if (distributions.containsKey(key)) {
            return distributions.get(key);
        } else {
            throw new InvalidParameterException();
        }
    }

    /**
     * Filters parameters by the given code.
     *
     * @param code the code to filter by
     * @return the filtered box
     */
    public MiniBox filter(String code) {
        return popParameters.filter(code);
    }

    /**
     * Compares two {@code Parameters} instances.
     *
     * <p>Instances are equal if (1) both parameters have the same population parameters and (2)
     * both parameters have the same distributions. Note that distributions are the same if they
     * have the same distribution parameters; the value pulled from each distribution is ignored.
     * For lazy instances, only distributions that have been built are compared.
     *
     * @param parameters the {@code Parameters} to compare to
     * @return {@code true} if contents match, {@code false} otherwise
     */
    public boolean compare(Parameters parameters) {
        HashSet<String> allKeys = new HashSet<>();
        allKeys.addAll(distributions.keySet());
        allKeys.addAll(parameters.distributions.keySet());

        for (String key : allKeys) {
            if (!distributions.containsKey(key)) {
                return false;
            } else if (!parameters.distributions.containsKey(key)) {
                return false;
            } else if (!distributions
                    .get(key)
                    .getParameters()
                    .compare(parameters.distributions.get(key).getParameters())) {
                return false;
            }
        }

        return popParameters.compare(parameters.popParameters);
    }
}
