package com.anankor.mod.flux.environment;

import com.anankor.mod.anankor;
import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The five established Environmental Flux concentration tiers in Anankeia.
 *
 * <p>Availability or missing data is represented separately by {@link EnvironmentalFluxSample}
 * rather than adding sentinel values here, and no unfinalized numeric values are attached.
 */
public enum EnvironmentalFluxConcentration implements StringRepresentable {
    LOW("low"),
    NORMAL("normal"),
    HIGH("high"),
    EXTREME("extreme"),
    CRITICAL("critical");

    public static final Codec<EnvironmentalFluxConcentration> CODEC =
            StringRepresentable.fromEnum(EnvironmentalFluxConcentration::values);

    private static final Map<String, EnvironmentalFluxConcentration> BY_ID = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(EnvironmentalFluxConcentration::getId, Function.identity()));

    private final String id;

    EnvironmentalFluxConcentration(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String getTranslationKey() {
        return "environment." + anankor.MODID + ".flux_concentration." + id;
    }

    /**
     * Parses a lowercase tier identifier cleanly without silently falling back to {@link #NORMAL}.
     */
    public static Optional<EnvironmentalFluxConcentration> fromId(@Nullable String id) {
        if (id == null) {
            return Optional.empty();
        }
        String normalized = id.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(BY_ID.get(normalized));
    }
}
