package app;

import ds.NavigationNetwork;
import ds.Road;
import ds.Route;
import io.NavigationNetworkReader;
import io.NavigationMapWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.List;
import java.util.ArrayList;

/** A classroom navigation demo: close a road, reopen it and penalise it temporarily. */
public class Main
{
    private Main()
    {
    }

    /** Optional arguments: JSON file, origin, destination and an optional incident road ID. */
    public static void main(String[] args) throws IOException
    {
        if (args.length != 0 && args.length != 3 && args.length != 4)
            throw new IllegalArgumentException("Use: Main [network.json origin destination [road-id]]");
        Path file = Path.of("data/northern-spain.json");
        String from = "Gijón";
        String to = "Madrid";
        if (args.length >= 3)
        {
            file = Path.of(args[0]);
            from = args[1];
            to = args[2];
        }
        NavigationNetwork network = NavigationNetworkReader.read(file);
        System.out.println("Network: " + network.localities().size() + " localities, "
                + network.roads().size() + " directed road alternatives");
        System.out.println("Map-derived distances: OpenStreetMap / OSRM snapshot; no live traffic.");
        System.out.println("Cost = kilometres + teaching penalty (equivalent-distance units).");
        System.out.println("Parallel alternatives from Oviedo to León:");
        for (Road road : network.roads())
            if (road.from().equals("Oviedo") && road.to().equals("León"))
                System.out.printf(Locale.ROOT, "  %s | %s | %.3f km%n", road.id(), road.name(), road.kilometres());
        List<Route> snapshots = new ArrayList<>();
        show(snapshots, "1. No incident (original weights)", network.route(from, to));
        // The incident affects every connection of the Pajares pass, in both directions,
        // or only the directed road given on the command line.
        List<Road> affected = new ArrayList<>();
        if (args.length == 4)
        {
            affected.add(network.road(args[3]));
            System.out.println("\nIncident: directed connection " + args[3]);
        }
        else
        {
            for (Road road : network.roads())
                if (road.usesCorridor("N-630-Pajares"))
                    affected.add(road);
            System.out.println("\nIncident: N-630-Pajares in both directions (" + affected.size()
                    + " represented connections)");
        }
        setClosed(affected, true);
        show(snapshots, "2. Road closed (affected connections cannot be used)", network.route(from, to));
        setClosed(affected, false);
        show(snapshots, "3. Road reopened (original weights restored)", network.route(from, to));
        // A small penalty keeps the road if the detour is still longer; a larger one does not.
        setPenalty(affected, 5);
        show(snapshots, "4. Light traffic (+5 cost units per affected connection)", network.route(from, to));
        setPenalty(affected, 10);
        show(snapshots, "5. Heavy traffic (+10 cost units per affected connection)", network.route(from, to));
        setPenalty(affected, 0);
        writeMap(file, snapshots, affected);
    }

    private static void setClosed(List<Road> roads, boolean closed)
    {
        for (Road road : roads)
            road.setClosed(closed);
    }

    private static void setPenalty(List<Road> roads, double penalty)
    {
        for (Road road : roads)
            road.setPenalty(penalty);
    }

    private static void writeMap(Path file, List<Route> snapshots, List<Road> affected)
            throws IOException
    {
        NavigationMapWriter.write(file, snapshots, affected, Path.of("bin/navigation-map.html"));
        System.out.println("Offline map: bin/navigation-map.html");
    }

    private static void show(List<Route> snapshots, String title, Route route)
    {
        snapshots.add(route);
        System.out.println("\n" + title);
        System.out.println("Route request: " + route.from + " -> " + route.to);
        if (!route.reachable())
        {
            System.out.println("No route from " + route.from + " to " + route.to);
            return;
        }
        System.out.println("Localities: " + route.localities);
        System.out.println("Selected directed road connections: " + route.legs.size());
        for (Route.Leg leg : route.legs)
            System.out.printf(Locale.ROOT, "  %s -> %s | %s | %s | %.3f km | penalty %.3f%n",
                    leg.from, leg.to, leg.roadId, leg.name, leg.kilometres, leg.penalty);
        System.out.printf(Locale.ROOT, "Physical distance: %.3f km; routing cost: %.3f%n",
                route.kilometres(), route.cost);
    }
}

