package arcade.patch.agent.module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import sim.util.Bag;
import ec.util.MersenneTwisterFast;
import arcade.core.agent.cell.CellState;
import arcade.core.env.location.Location;
import arcade.core.util.MiniBox;
import arcade.core.util.Parameters;
import arcade.patch.agent.cell.PatchCell;
import arcade.patch.agent.cell.PatchCellContainer;
import arcade.patch.agent.cell.PatchCellTissue;
import arcade.patch.env.grid.PatchGrid;
import arcade.patch.env.lattice.PatchLattice;
import arcade.patch.env.location.PatchLocation;
import arcade.patch.sim.PatchSimulation;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static arcade.patch.util.PatchEnums.State;

public final class PatchModuleProliferationTest {
    PatchSimulation simMock;

    PatchLocation locationMock;

    Parameters parametersMock;

    PatchGrid gridMock;

    PatchLattice ecmLatticeMock;

    MersenneTwisterFast randomMock;

    PatchCellContainer baseContainer;

    static class PatchCellMock extends PatchCellTissue {
        PatchCellMock(PatchCellContainer container, Location location, Parameters parameters) {
            super(container, location, parameters, null);
        }

        @Override
        public PatchCellContainer make(int newID, CellState newState, MersenneTwisterFast random) {
            return null;
        }
    }

    @BeforeEach
    public void setupMocks() {
        simMock = mock(PatchSimulation.class);
        locationMock = mock(PatchLocation.class);
        gridMock = mock(PatchGrid.class);
        ecmLatticeMock = mock(PatchLattice.class);
        randomMock = mock(MersenneTwisterFast.class);
        parametersMock = spy(new Parameters(new MiniBox(), null, null));
        baseContainer =
                new PatchCellContainer(1, 1, 1, 100, 10, State.QUIESCENT, 50.0, 10.0, 50.0, 10.0);

        doReturn(gridMock).when(simMock).getGrid();
        doReturn(0.5).when(randomMock).nextDouble();

        // Glucose is identical everywhere so ECM is the only differentiator.
        PatchLattice glucoseLattice = mock(PatchLattice.class);
        MiniBox boxMock = mock(MiniBox.class);
        doReturn(boxMock).when(glucoseLattice).getParameters();
        doReturn(glucoseLattice).when(simMock).getLattice("GLUCOSE");
        doReturn(100.0).when(boxMock).getDouble("generator/CONCENTRATION");
        doReturn(50.0).when(glucoseLattice).getAverageValue(any(Location.class));

        doReturn(1).when(locationMock).getPlanarIndex();
        doReturn(5.0).when(locationMock).getPlanarDistance();
    }

    private PatchCell makeCell(double ecmBlockThreshold) {
        doReturn(0.0).when(parametersMock).getDouble(any(String.class));
        doReturn(0).when(parametersMock).getInt(any(String.class));
        doReturn(ecmBlockThreshold).when(parametersMock).getDouble("ECM_BLOCK_THRESHOLD");
        doReturn(0.0).when(parametersMock).getDouble("AFFINITY");
        doReturn(0.0).when(parametersMock).getDouble("ACCURACY");
        return spy(new PatchCellMock(baseContainer, locationMock, parametersMock));
    }

    private PatchLocation makeCandidate(double ecmDensity) {
        PatchLocation candidate = mock(PatchLocation.class);
        doReturn(1).when(candidate).getPlanarIndex();
        doReturn(5.0).when(candidate).getPlanarDistance();
        doReturn(ecmDensity).when(ecmLatticeMock).getAverageValue(candidate);
        return candidate;
    }

    @Test
    public void selectBestLocation_ecmOff_ignoresECM() {
        PatchCell cell = makeCell(0.0);
        PatchLocation candidate = makeCandidate(10.0);
        Bag locations = new Bag();
        locations.add(candidate);
        doReturn(locations).when(cell).findFreeLocations(simMock);

        assertEquals(candidate, cell.selectBestLocation(simMock, randomMock));
    }

    @Test
    public void selectBestLocation_locationAboveECMThreshold_isExcluded() {
        doReturn(ecmLatticeMock).when(simMock).getLattice("ECM_DENSITY");
        PatchCell cell = makeCell(1.0);
        PatchLocation blocked = makeCandidate(1.0);
        PatchLocation accessible = makeCandidate(0.5);
        Bag locations = new Bag();
        locations.add(blocked);
        locations.add(accessible);
        doReturn(locations).when(cell).findFreeLocations(simMock);

        assertEquals(accessible, cell.selectBestLocation(simMock, randomMock));
    }

    @Test
    public void selectBestLocation_allLocationsAboveECMThreshold_returnsNull() {
        doReturn(ecmLatticeMock).when(simMock).getLattice("ECM_DENSITY");
        PatchCell cell = makeCell(1.0);
        Bag locations = new Bag();
        locations.add(makeCandidate(2.0));
        doReturn(locations).when(cell).findFreeLocations(simMock);

        assertNull(cell.selectBestLocation(simMock, randomMock));
    }

    @Test
    public void selectBestLocation_prefersLowerECMDensity() {
        doReturn(ecmLatticeMock).when(simMock).getLattice("ECM_DENSITY");
        PatchCell cell = makeCell(1.0);
        PatchLocation lowDensity = makeCandidate(0.2);
        PatchLocation highDensity = makeCandidate(0.8);
        Bag locations = new Bag();
        locations.add(highDensity);
        locations.add(lowDensity);
        doReturn(locations).when(cell).findFreeLocations(simMock);

        assertEquals(lowDensity, cell.selectBestLocation(simMock, randomMock));
    }
}
