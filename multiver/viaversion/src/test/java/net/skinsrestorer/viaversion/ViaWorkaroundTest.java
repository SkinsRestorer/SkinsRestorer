/*
 * SkinsRestorer
 * Copyright (C) 2026  SkinsRestorer Team
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package net.skinsrestorer.viaversion;

import com.viaversion.viabackwards.protocol.v1_16to1_15_2.Protocol1_16To1_15_2;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.ViaManager;
import com.viaversion.viaversion.api.connection.ConnectionManager;
import com.viaversion.viaversion.api.connection.ProtocolInfo;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.exception.InformativeException;
import com.viaversion.viaversion.protocols.v1_14_4to1_15.packet.ClientboundPackets1_15;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.NoSuchElementException;
import java.util.UUID;

class ViaWorkaroundTest {
    private static final UUID PLAYER_ID = UUID.randomUUID();
    private static final ViaPacketData PACKET_DATA = new ViaPacketData(PLAYER_ID, 0, 1L, 0, false);

    @Test
    void fallsBackToNormalRespawnWhenProtocolPipelineIsMissing() {
        ViaManager viaManager = Mockito.mock(ViaManager.class);
        ConnectionManager connectionManager = Mockito.mock(ConnectionManager.class);
        UserConnection connection = Mockito.mock(UserConnection.class);
        ProtocolInfo protocolInfo = Mockito.mock(ProtocolInfo.class);
        PacketWrapper packet = Mockito.mock(PacketWrapper.class);

        Mockito.when(viaManager.getConnectionManager()).thenReturn(connectionManager);
        Mockito.when(connectionManager.getConnectedClient(PLAYER_ID)).thenReturn(connection);
        Mockito.when(connection.getProtocolInfo()).thenReturn(protocolInfo);
        Mockito.when(protocolInfo.protocolVersion()).thenReturn(ProtocolVersion.v1_12_2);
        Mockito.doThrow(new InformativeException(new NoSuchElementException(Protocol1_16To1_15_2.class.getName())))
                .when(packet).send(Protocol1_16To1_15_2.class);

        try (MockedStatic<Via> via = Mockito.mockStatic(Via.class);
             MockedStatic<PacketWrapper> wrapper = Mockito.mockStatic(PacketWrapper.class)) {
            via.when(Via::getManager).thenReturn(viaManager);
            wrapper.when(() -> PacketWrapper.create(ClientboundPackets1_15.RESPAWN, connection)).thenReturn(packet);

            Assertions.assertTrue(ViaWorkaround.sendCustomPacketVia(PACKET_DATA),
                    "a missing ViaBackwards protocol must fall back to the normal respawn packet");
        }
    }

    @Test
    void sendsPacketDirectlyWhenProtocolPipelineIsAvailable() {
        ViaManager viaManager = Mockito.mock(ViaManager.class);
        ConnectionManager connectionManager = Mockito.mock(ConnectionManager.class);
        UserConnection connection = Mockito.mock(UserConnection.class);
        ProtocolInfo protocolInfo = Mockito.mock(ProtocolInfo.class);
        PacketWrapper packet = Mockito.mock(PacketWrapper.class);

        Mockito.when(viaManager.getConnectionManager()).thenReturn(connectionManager);
        Mockito.when(connectionManager.getConnectedClient(PLAYER_ID)).thenReturn(connection);
        Mockito.when(connection.getProtocolInfo()).thenReturn(protocolInfo);
        Mockito.when(protocolInfo.protocolVersion()).thenReturn(ProtocolVersion.v1_12_2);

        try (MockedStatic<Via> via = Mockito.mockStatic(Via.class);
             MockedStatic<PacketWrapper> wrapper = Mockito.mockStatic(PacketWrapper.class)) {
            via.when(Via::getManager).thenReturn(viaManager);
            wrapper.when(() -> PacketWrapper.create(ClientboundPackets1_15.RESPAWN, connection)).thenReturn(packet);

            Assertions.assertFalse(ViaWorkaround.sendCustomPacketVia(PACKET_DATA));
            Mockito.verify(packet).send(Protocol1_16To1_15_2.class);
        }
    }

    @Test
    void throwsUnexpectedSendFailures() {
        assertUnexpectedFailurePropagates(
                new InformativeException(new IllegalStateException("serialization failed")));
        assertUnexpectedFailurePropagates(
                new InformativeException(new NoSuchElementException("unrelated lookup failed")));
    }

    private static void assertUnexpectedFailurePropagates(InformativeException failure) {
        ViaManager viaManager = Mockito.mock(ViaManager.class);
        ConnectionManager connectionManager = Mockito.mock(ConnectionManager.class);
        UserConnection connection = Mockito.mock(UserConnection.class);
        ProtocolInfo protocolInfo = Mockito.mock(ProtocolInfo.class);
        PacketWrapper packet = Mockito.mock(PacketWrapper.class);

        Mockito.when(viaManager.getConnectionManager()).thenReturn(connectionManager);
        Mockito.when(connectionManager.getConnectedClient(PLAYER_ID)).thenReturn(connection);
        Mockito.when(connection.getProtocolInfo()).thenReturn(protocolInfo);
        Mockito.when(protocolInfo.protocolVersion()).thenReturn(ProtocolVersion.v1_12_2);
        Mockito.doThrow(failure).when(packet).send(Protocol1_16To1_15_2.class);

        try (MockedStatic<Via> via = Mockito.mockStatic(Via.class);
             MockedStatic<PacketWrapper> wrapper = Mockito.mockStatic(PacketWrapper.class)) {
            via.when(Via::getManager).thenReturn(viaManager);
            wrapper.when(() -> PacketWrapper.create(ClientboundPackets1_15.RESPAWN, connection)).thenReturn(packet);

            Assertions.assertThrows(RuntimeException.class,
                    () -> ViaWorkaround.sendCustomPacketVia(PACKET_DATA),
                    "an unexpected send failure must propagate to the caller");
        }
    }
}
