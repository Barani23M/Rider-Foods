import { useEffect, useRef, useState } from "react";
import { Circle, CircleMarker, MapContainer, TileLayer, useMap } from "react-leaflet";
import "leaflet/dist/leaflet.css";

type Position = {
  latitude: number;
  longitude: number;
  accuracy: number;
};

function FollowPosition({ position }: { position: Position }) {
  const map = useMap();

  useEffect(() => {
    map.setView([position.latitude, position.longitude], Math.max(map.getZoom(), 16), { animate: true });
  }, [map, position.latitude, position.longitude]);

  return null;
}

export default function LiveLocationMap() {
  const [position, setPosition] = useState<Position | null>(null);
  const [watching, setWatching] = useState(false);
  const [error, setError] = useState("");
  const watchId = useRef<number | null>(null);

  useEffect(() => () => {
    if (watchId.current !== null) navigator.geolocation.clearWatch(watchId.current);
  }, []);

  function startSharing() {
    if (!navigator.geolocation) {
      setError("Location is not supported by this browser.");
      return;
    }

    setError("");
    setWatching(true);
    try {
      watchId.current = navigator.geolocation.watchPosition(
        ({ coords }) => setPosition({
          latitude: coords.latitude,
          longitude: coords.longitude,
          accuracy: coords.accuracy,
        }),
        (locationError) => {
          const messages: Record<number, string> = {
            1: "Allow location access in your browser to show your position on the map.",
            2: "Your location is unavailable right now. Check device location services and try again.",
            3: "Location timed out. Try again when you have a clearer GPS signal.",
          };
          setError(messages[locationError.code] ?? "Could not read your current location.");
          if (watchId.current !== null) navigator.geolocation.clearWatch(watchId.current);
          watchId.current = null;
          setWatching(false);
        },
        { enableHighAccuracy: true, maximumAge: 10_000, timeout: 20_000 },
      );
    } catch (locationError) {
      setWatching(false);
      setError(locationError instanceof Error ? locationError.message : "Could not start location sharing.");
    }
  }

  function stopSharing() {
    if (watchId.current !== null) navigator.geolocation.clearWatch(watchId.current);
    watchId.current = null;
    setWatching(false);
  }

  const tileUrl = import.meta.env.VITE_OSM_TILE_URL || "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png";

  return (
    <section className="live-location-card" aria-labelledby="live-location-title">
      <div className="live-location-heading">
        <div>
          <p className="section-kicker">LIVE LOCATION</p>
          <h2 id="live-location-title">Your map</h2>
        </div>
        {watching && <span className="location-live-pill"><i /> GPS ON</span>}
      </div>
      {position ? (
        <MapContainer
          center={[position.latitude, position.longitude]}
          zoom={16}
          scrollWheelZoom
          className="live-location-map"
          aria-label="Map showing your current location"
        >
          <TileLayer
            attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap contributors</a>'
            url={tileUrl}
          />
          <FollowPosition position={position} />
          <Circle
            center={[position.latitude, position.longitude]}
            radius={Math.min(position.accuracy, 1000)}
            pathOptions={{ color: "#2e8a56", fillColor: "#2e8a56", fillOpacity: 0.12, weight: 1 }}
          />
          <CircleMarker
            center={[position.latitude, position.longitude]}
            radius={8}
            pathOptions={{ color: "#fff", fillColor: "#2e8a56", fillOpacity: 1, weight: 3 }}
          />
        </MapContainer>
      ) : (
        <div className="live-location-empty">
          <span aria-hidden="true">⌖</span>
          <strong>See your real position on the map</strong>
          <p>Location permission is requested only when you choose to start GPS.</p>
        </div>
      )}
      <div className="live-location-footer">
        <p>
          {position
            ? `GPS accuracy about ${Math.max(1, Math.round(position.accuracy))} m. This preview keeps coordinates in this browser only.`
            : "Map tiles load from OpenStreetMap. Your GPS is not sent to Rider Foods in this preview."}
        </p>
        <button type="button" className="location-action" onClick={watching ? stopSharing : startSharing}>
          {watching ? "Stop sharing location" : position ? "Refresh my location" : "Use my current location"}
        </button>
      </div>
      {error && <p className="location-error" role="alert">{error}</p>}
    </section>
  );
}
