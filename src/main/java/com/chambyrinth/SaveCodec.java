package com.chambyrinth;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.LocalDate;
import java.util.*;

/** Only constructs the declared record types of our two schemas. No class names come from disk. */
final class SaveCodec {
    private SaveCodec() {}

    static String encode(Record data) {
        return SaveJson.write(tree(data));
    }

    private static Object tree(Object item) {
        return switch (item) {
            case null -> null;
            case Enum<?> e -> e.name();
            case LocalDate date -> date.toString();
            case Collection<?> items -> items.stream().map(SaveCodec::tree).toList();
            case Map<?,?> map -> {
                var fields = new LinkedHashMap<String,Object>();
                map.forEach((key,value) -> fields.put(tree(key).toString(), tree(value)));
                yield fields;
            }
            case Record record -> {
                var fields = new LinkedHashMap<String,Object>();
                try {
                    for (var component : record.getClass().getRecordComponents())
                        fields.put(component.getName(), tree(component.getAccessor().invoke(record)));
                } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
                yield fields;
            }
            default -> item;
        };
    }

    static <T extends Record> T decode(String json, Class<T> schema) {
        Object root = SaveJson.parse(json);
        if (!(root instanceof Map<?,?> fields) || !Long.valueOf(1).equals(fields.get("schemaVersion")))
            throw new IllegalArgumentException("Unsupported save version");
        return schema.cast(read(root, schema));
    }

    private static Object read(Object value, Type type) {
        if (type instanceof ParameterizedType container) {
            Type[] args = container.getActualTypeArguments();
            if (container.getRawType() == Map.class) {
                var result = new LinkedHashMap<>();
                ((Map<?,?>)value).forEach((key,item) -> {
                    Object k = args[0] == Integer.class ? Integer.valueOf((String)key) : read(key, args[0]);
                    result.put(k, Objects.requireNonNull(read(item, args[1])));
                });
                return Collections.unmodifiableMap(result);
            }
            var items = ((List<?>)value).stream().map(item -> Objects.requireNonNull(read(item, args[0]))).toList();
            return container.getRawType() == Set.class ? Collections.unmodifiableSet(new LinkedHashSet<>(items)) : items;
        }
        Class<?> target = (Class<?>)type;
        if (value == null && !target.isPrimitive()) return null;
        if (target == int.class || target == Integer.class) return Math.toIntExact((Long)value);
        if (target == long.class) return (Long)value;
        if (target == double.class || target == Double.class) return ((Number)value).doubleValue();
        if (target == boolean.class) return (Boolean)value;
        if (target == String.class) return (String)value;
        if (target == LocalDate.class) return LocalDate.parse((String)value);
        if (target.isEnum()) {
            for (var constant : target.getEnumConstants())
                if (((Enum<?>)constant).name().equals(value)) return constant;
            throw new IllegalArgumentException("Unknown " + target.getSimpleName());
        }
        var fields = (Map<?,?>)value;
        var components = target.getRecordComponents();
        var types = new Class<?>[components.length];
        var args = new Object[components.length];
        for (int i=0; i<components.length; i++) {
            var field = components[i];
            types[i] = field.getType();
            if (target==PlayerProfile.State.class
                    && (field.getName().equals("modLinks") || field.getName().equals("props"))
                    && !fields.containsKey(field.getName())) {
                args[i]=Set.of();
                continue;
            }
            if (target == WorkshopStrategy.State.class && field.getName().equals("freeNudgesLeft")
                    && !fields.containsKey(field.getName()) && fields.get("freeNudgeLeft") instanceof Boolean free) {
                args[i] = free ? 1 : 0;
                continue;
            }
            if (target == WeaponState.Gun.class && !fields.containsKey(field.getName())) {
                if (field.getName().equals("progress")) { args[i] = null; continue; }
                if (field.getName().equals("storedRounds")) { args[i] = 0; continue; }
                if (field.getName().equals("chamberTime")) { args[i] = 0.0; continue; }
            }
            // Older shops have no reroll entitlement and used sold slots to track the first sale.
            if (target == RunEconomy.ShopState.class && !fields.containsKey(field.getName())) {
                switch (field.getName()) {
                    case "freeRefreshes", "refreshCount" -> { args[i] = 0; continue; }
                    case "creditLocked" -> {
                        if (!(fields.get("sold") instanceof List<?> sold)) throw new IllegalArgumentException("Missing sold");
                        args[i] = !sold.isEmpty();
                        continue;
                    }
                }
            }
            // Version 1 machines predating the workshop upgrade have no strategy state.
            if (!fields.containsKey(field.getName()) && !(target == SlotMachine.State.class && field.getName().equals("strategy")))
                throw new IllegalArgumentException("Missing " + field.getName());
            args[i] = read(fields.get(field.getName()), field.getGenericType());
        }
        try {
            return target.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException e) { throw new IllegalArgumentException("Invalid " + target.getSimpleName(), e); }
    }
}
