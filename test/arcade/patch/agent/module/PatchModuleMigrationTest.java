package arcade.patch.agent.module;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ec.util.MersenneTwisterFast;
import arcade.core.util.MiniBox;
import arcade.core.util.Parameters;
import arcade.patch.agent.cell.PatchCell;
import arcade.patch.agent.cell.PatchCellCART;
import arcade.patch.env.grid.PatchGrid;
import arcade.patch.env.lattice.PatchLattice;
import arcade.patch.env.location.PatchLocation;
import arcade.patch.sim.PatchSimulation;
import static org.mockito.Mockito.*;
import static arcade.patch.util.PatchEnums.State;

public final class PatchModuleMigrationTest {
    PatchSimulation simMock;

    PatchGrid gridMock;

    PatchLocation locationMock;

    PatchLattice ecmLatticeMock;

    Parameters parametersMock;

    MersenneTwisterFast randomMock;

    @BeforeEach
    public void setupMocks() {
        simMock = mock(PatchSimulation.class);
        gridMock = mock(PatchGrid.class);
        locationMock = mock(PatchLocation.class);
        ecmLatticeMock = mock(PatchLattice.class);
        randomMock = mock(MersenneTwisterFast.class);
        parametersMock = spy(new Parameters(new MiniBox(), null, null));

        doReturn(gridMock).when(simMock).getGrid();

        // Default migration duration = coordinate size / migration rate = 1 tick.
        doReturn(2.0).when(parametersMock).getDouble("migration/MIGRATION_RATE");
        doReturn(2.0).when(locationMock).getCoordinateSize();
    }

    private PatchCell makeCell(PatchCell cell) {
        doReturn(parametersMock).when(cell).getParameters();
        doReturn(locationMock).when(cell).getLocation();
        return cell;
    }

    @Test
    public void step_noECM_movesAfterDefaultDuration() {
        // simMock.getLattice("ECM_DENSITY") is unstubbed (null), so ECM is off.
        PatchCell cell = makeCell(mock(PatchCell.class));
        PatchLocation newLocation = mock(PatchLocation.class);
        doReturn(newLocation).when(cell).selectBestLocation(simMock, randomMock);
        PatchModuleMigration module = new PatchModuleMigration(cell);

        module.step(randomMock, simMock);
        module.step(randomMock, simMock);
        verify(gridMock, never()).moveObject(cell, locationMock, newLocation);

        module.step(randomMock, simMock);
        verify(gridMock).moveObject(cell, locationMock, newLocation);
        verify(cell).setState(State.UNDEFINED);
    }

    @Test
    public void step_withECM_delaysMovement() {
        doReturn(ecmLatticeMock).when(simMock).getLattice("ECM_DENSITY");
        // Density equals K (0.5), so rate is halved and duration doubles (1 -> 2 ticks).
        doReturn(0.5).when(ecmLatticeMock).getAverageValue(locationMock);

        PatchCell cell = makeCell(mock(PatchCell.class));
        PatchLocation newLocation = mock(PatchLocation.class);
        doReturn(newLocation).when(cell).selectBestLocation(simMock, randomMock);
        PatchModuleMigration module = new PatchModuleMigration(cell);

        module.step(randomMock, simMock);
        module.step(randomMock, simMock);
        module.step(randomMock, simMock);
        verify(gridMock, never()).moveObject(cell, locationMock, newLocation);

        module.step(randomMock, simMock);
        verify(gridMock).moveObject(cell, locationMock, newLocation);
    }

    @Test
    public void step_noNewLocation_setsQuiescent() {
        PatchCell cell = makeCell(mock(PatchCell.class));
        doReturn(null).when(cell).selectBestLocation(simMock, randomMock);
        PatchModuleMigration module = new PatchModuleMigration(cell);

        module.step(randomMock, simMock);
        module.step(randomMock, simMock);
        module.step(randomMock, simMock);

        verify(cell).setState(State.QUIESCENT);
    }

    @Test
    public void step_noNewLocationForCART_setsPaused() {
        PatchCell cell = makeCell(mock(PatchCellCART.class));
        doReturn(null).when(cell).selectBestLocation(simMock, randomMock);
        PatchModuleMigration module = new PatchModuleMigration(cell);

        module.step(randomMock, simMock);
        module.step(randomMock, simMock);
        module.step(randomMock, simMock);

        verify(cell).setState(State.PAUSED);
    }
}
