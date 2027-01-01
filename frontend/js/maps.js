(() => {
  let mapsPromise;
  let mapInstance;
  let directionsRenderer;
  let lastMessage = "";

  function loadMaps() {
    if (window.google?.maps) return Promise.resolve(window.google.maps);
    if (mapsPromise) return mapsPromise;
    const key = window.QUICKTRACK_MAPS_KEY?.trim();
    if (!key) return Promise.reject(new Error("Set a restricted browser key in js/maps-config.js to enable Google Maps."));
    mapsPromise = new Promise((resolve, reject) => {
      const callbackName = "quickTrackMapsReady";
      window[callbackName] = () => resolve(window.google.maps);
      window.gm_authFailure = () => {
        lastMessage = "Google Maps rejected this key. Check key restrictions, enabled APIs, and billing.";
        document.querySelector("#map-message").textContent = lastMessage;
        reject(new Error(lastMessage));
      };
      const script = document.createElement("script");
      script.src = `https://maps.googleapis.com/maps/api/js?key=${encodeURIComponent(key)}&callback=${callbackName}&loading=async&v=weekly`;
      script.async = true;
      script.onerror = () => reject(new Error("Google Maps could not load. Check the browser key and network connection."));
      document.head.append(script);
    });
    return mapsPromise;
  }

  function geocode(address) {
    return loadMaps().then((maps) => new Promise((resolve, reject) => {
      new maps.Geocoder().geocode({ address }, (results, status) => {
        if (status !== "OK" || !results?.[0]) return reject(new Error(`Could not locate address (${status}).`));
        const point = results[0].geometry.location;
        resolve({ latitude: point.lat(), longitude: point.lng() });
      });
    }));
  }

  async function resolvePoint(point) {
    if (point?.latitude != null && point?.longitude != null) {
      return { lat: point.latitude, lng: point.longitude, label: point.label || "Parcel location" };
    }
    if (point?.label) {
      const found = await geocode(point.label);
      return { lat: found.latitude, lng: found.longitude, label: point.label };
    }
    return null;
  }

  async function showParcelMap(parcelId, trackingNumber) {
    const dialog = document.querySelector("#map-dialog");
    const message = document.querySelector("#map-message");
    const mapHost = document.querySelector("#parcel-map");
    document.querySelector("#map-title").textContent = trackingNumber || "Parcel map";
    dialog.showModal();
    message.className = "muted";
    message.textContent = "Loading parcel location…";
    mapHost.replaceChildren();

    try {
      const [maps, data] = await Promise.all([
        loadMaps(),
        apiRequest(`/parcels/${encodeURIComponent(parcelId)}/map`)
      ]);
      const [pickup, destination, scan] = await Promise.all([
        resolvePoint(data.pickup).catch(() => null),
        resolvePoint(data.destination).catch(() => null),
        data.lastRecordedLocation ? resolvePoint(data.lastRecordedLocation).catch(() => null) : Promise.resolve(null)
      ]);
      const center = scan || pickup || destination || { lat: 20, lng: 0 };
      mapInstance = new maps.Map(mapHost, { center: { lat: center.lat, lng: center.lng }, zoom: 6, mapTypeControl: false, streetViewControl: false });
      directionsRenderer = new maps.DirectionsRenderer({ map: mapInstance, suppressMarkers: true, polylineOptions: { strokeColor: "#f47a42", strokeWeight: 5 } });
      const bounds = new maps.LatLngBounds();
      if (pickup) {
        new maps.Marker({ map: mapInstance, position: pickup, label: "P", title: `Pickup · ${pickup.label}` });
        bounds.extend(pickup);
      }
      if (destination) {
        new maps.Marker({ map: mapInstance, position: destination, label: "D", title: `Destination · ${destination.label}` });
        bounds.extend(destination);
      }
      if (scan) {
        new maps.Marker({ map: mapInstance, position: scan, title: `Last recorded location · ${scan.label}`, icon: { path: maps.SymbolPath.CIRCLE, scale: 8, fillColor: "#247b61", fillOpacity: 1, strokeColor: "#ffffff", strokeWeight: 2 } });
        bounds.extend(scan);
      }
      message.textContent = "Planned delivery route and last recorded scan location. Parcel location is not live GPS.";
      if (pickup && destination) {
        new maps.DirectionsService().route({ origin: pickup, destination, travelMode: maps.TravelMode.DRIVING }, (result, status) => {
          if (status === "OK") {
            directionsRenderer.setDirections(result);
            const routeBounds = result.routes?.[0]?.bounds || bounds;
            if (scan) routeBounds.extend(scan);
            mapInstance.fitBounds(routeBounds);
          } else {
            message.textContent = `Markers are shown, but route calculation failed (${status}). Check Directions API access and quota.`;
            mapInstance.fitBounds(bounds);
          }
        });
      } else if (bounds.isEmpty()) {
        message.textContent = "No saved coordinates and addresses could not be geocoded. Map pins are unavailable for this parcel.";
      } else {
        message.textContent = "Some addresses or the last scan location could not be geocoded. Showing available parcel points.";
        mapInstance.fitBounds(bounds);
      }
      window.setTimeout(() => maps.event.trigger(mapInstance, "resize"), 100);
    } catch (error) {
      message.className = "map-error";
      message.textContent = lastMessage || error.message;
    }
  }

  window.quickTrackMaps = { load: loadMaps, geocode, showParcelMap };
  document.querySelector("#close-map").addEventListener("click", () => document.querySelector("#map-dialog").close());
})();
