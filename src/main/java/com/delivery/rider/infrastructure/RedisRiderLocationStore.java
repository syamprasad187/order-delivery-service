package com.delivery.rider.infrastructure;

import com.delivery.rider.domain.RiderLocation;
import com.delivery.rider.domain.RiderLocationStore;
import com.delivery.shared.geo.GeoPoint;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands.DistanceUnit;
import org.springframework.data.redis.connection.RedisGeoCommands.GeoSearchCommandArgs;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Repository;

/** Keeps positions in a geo set, and the time each rider was last seen in a sorted set. */
@Repository
class RedisRiderLocationStore implements RiderLocationStore {

    static final String MOVEMENTS = "riders:movements";

    private static final String LOCATIONS = "riders:locations";
    private static final String LAST_SEEN = "riders:last-seen";

    /** Saves position and time and announces the move, all in one round trip on the shared connection. */
    private static final RedisScript<Void> SAVE = RedisScript.of("""
            for i = 2, #ARGV, 3 do
                redis.call('ZADD', KEYS[1], ARGV[1], ARGV[i])
                redis.call('GEOADD', KEYS[2], ARGV[i + 1], ARGV[i + 2], ARGV[i])
                redis.call('PUBLISH', KEYS[3], ARGV[i])
            end
            """);

    /** Runs as one step, so a rider who pings at the same moment is not removed. */
    private static final RedisScript<Void> REMOVE_SILENT = RedisScript.of("""
            local silent = redis.call('ZRANGEBYSCORE', KEYS[1], '-inf', ARGV[1], 'LIMIT', 0, 1000)
            if #silent > 0 then
                redis.call('ZREM', KEYS[1], unpack(silent))
                redis.call('ZREM', KEYS[2], unpack(silent))
            end
            """);

    private final StringRedisTemplate redis;

    RedisRiderLocationStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public void saveAll(List<RiderLocation> locations, Instant seenAt) {
        List<String> arguments = new ArrayList<>();
        arguments.add(String.valueOf(seenAt.toEpochMilli()));
        for (RiderLocation location : locations) {
            arguments.add(location.riderId().toString());
            arguments.add(location.point().lng().toString());
            arguments.add(location.point().lat().toString());
        }
        redis.execute(SAVE, List.of(LAST_SEEN, LOCATIONS, MOVEMENTS), arguments.toArray());
    }

    @Override
    public Optional<GeoPoint> find(UUID riderId, Instant seenAfter) {
        String member = riderId.toString();
        Double lastSeen = redis.opsForZSet().score(LAST_SEEN, member);
        if (lastSeen == null || lastSeen < seenAfter.toEpochMilli()) {
            return Optional.empty();
        }
        // The position is null when the rider was removed after the check above.
        return redis.opsForGeo().position(LOCATIONS, member).stream()
                .filter(Objects::nonNull)
                .findFirst()
                .map(point -> new GeoPoint(point.getY(), point.getX()));
    }

    @Override
    public List<UUID> findNearest(GeoPoint center, double radiusMeters, Instant seenAfter) {
        List<String> nearby = redis.opsForGeo()
                .search(LOCATIONS,
                        GeoReference.fromCoordinate(toPoint(center)),
                        new Distance(radiusMeters, DistanceUnit.METERS),
                        GeoSearchCommandArgs.newGeoSearchArgs().sortAscending())
                .getContent().stream()
                .map(result -> result.getContent().getName())
                .toList();
        if (nearby.isEmpty()) {
            return List.of();
        }
        List<Double> lastSeen = redis.opsForZSet().score(LAST_SEEN, nearby.toArray());
        return IntStream.range(0, nearby.size())
                .filter(index -> lastSeen.get(index) != null && lastSeen.get(index) >= seenAfter.toEpochMilli())
                .mapToObj(index -> UUID.fromString(nearby.get(index)))
                .toList();
    }

    @Override
    public void removeNotSeenSince(Instant cutoff) {
        redis.execute(REMOVE_SILENT, List.of(LAST_SEEN, LOCATIONS), "(" + cutoff.toEpochMilli());
    }

    private static Point toPoint(GeoPoint point) {
        return new Point(point.lng(), point.lat());
    }
}
