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
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.NoSuchElementException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ViaWorkaroundTest {
    private static final UUID PLAYER_ID = UUID.randomUUID();
    private static final ViaPacketData PACKET_DATA = new ViaPacketData(PLAYER_ID, 0, 1L, 0, false);

    @Test
    void fallsBackToNormalRespawnWhenProtocolPipelineIsMissing() {
        ViaManager viaManager = mock(ViaManager.class);
        ConnectionManager connectionManager = mock(ConnectionManager.class);
        UserConnection connection = mock(UserConnection.class);
        ProtocolInfo protocolInfo = mock(ProtocolInfo.class);
        PacketWrapper packet = mock(PacketWrapper.class);

        when(viaManager.getConnectionManager()).thenReturn(connectionManager);
        when(connectionManager.getConnectedClient(PLAYER_ID)).thenReturn(connection);
        when(connection.getProtocolInfo()).thenReturn(protocolInfo);
        when(protocolInfo.protocolVersion()).thenReturn(ProtocolVersion.v1_12_2);
        doThrow(new InformativeException(new NoSuchElementException(Protocol1_16To1_15_2.class.getName())))
                .when(packet).send(Protocol1_16To1_15_2.class);

        try (MockedStatic<Via> via = mockStatic(Via.class);
             MockedStatic<PacketWrapper> wrapper = mockStatic(PacketWrapper.class)) {
            via.when(Via::getManager).thenReturn(viaManager);
            wrapper.when(() -> PacketWrapper.create(ClientboundPackets1_15.RESPAWN, connection)).thenReturn(packet);

            assertTrue(ViaWorkaround.sendCustomPacketVia(PACKET_DATA),
                    "a missing ViaBackwards protocol must fall back to the normal respawn packet");
        }
    }

    @Test
    void sendsPacketDirectlyWhenProtocolPipelineIsAvailable() {
        ViaManager viaManager = mock(ViaManager.class);
        ConnectionManager connectionManager = mock(ConnectionManager.class);
        UserConnection connection = mock(UserConnection.class);
        ProtocolInfo protocolInfo = mock(ProtocolInfo.class);
        PacketWrapper packet = mock(PacketWrapper.class);

        when(viaManager.getConnectionManager()).thenReturn(connectionManager);
        when(connectionManager.getConnectedClient(PLAYER_ID)).thenReturn(connection);
        when(connection.getProtocolInfo()).thenReturn(protocolInfo);
        when(protocolInfo.protocolVersion()).thenReturn(ProtocolVersion.v1_12_2);

        try (MockedStatic<Via> via = mockStatic(Via.class);
             MockedStatic<PacketWrapper> wrapper = mockStatic(PacketWrapper.class)) {
            via.when(Via::getManager).thenReturn(viaManager);
            wrapper.when(() -> PacketWrapper.create(ClientboundPackets1_15.RESPAWN, connection)).thenReturn(packet);

            assertFalse(ViaWorkaround.sendCustomPacketVia(PACKET_DATA));
            verify(packet).send(Protocol1_16To1_15_2.class);
        }
    }
}
