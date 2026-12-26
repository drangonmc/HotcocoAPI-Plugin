package cn.hotcoco.api.internal.ui;

import cn.hotcoco.api.ui.PlayerChoice;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class DirectoryTest {
    @Test void directoryReadsActualPlayersWithoutLookingUpUnrelatedCachedNames(@TempDir Path root) throws Exception {
        var alice = UUID.randomUUID();
        var bob = UUID.randomUUID();
        var data = Files.createDirectories(root.resolve("players/data"));
        Files.createFile(data.resolve(alice + ".dat"));
        Files.writeString(root.resolve("usercache.json"), """
                [{"name":"Alice","uuid":"%s"},{"name":"NeverJoined","uuid":"%s"}]
                """.formatted(alice, UUID.randomUUID()));
        try (var out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(data.resolve(bob + ".dat"))))) {
            out.writeByte(10); out.writeUTF("");
            out.writeByte(8); out.writeUTF("lastKnownName"); out.writeUTF("WrongLevel");
            out.writeByte(10); out.writeUTF("bukkit");
            out.writeByte(8); out.writeUTF("lastKnownName"); out.writeUTF("Bob");
            out.writeByte(0); out.writeByte(0);
        }
        var roster = LocalPlayers.load(root, root.resolve("usercache.json"));
        assertEquals(2,roster.size());
        assertEquals("Alice",roster.get(alice));
        assertEquals("Bob",roster.get(bob));
    }

    @Test void selectionUsesIdsAndSortsOnlineFirst() {
        var a = new PlayerChoice(UUID.randomUUID(),"Alice",false);
        var b = new PlayerChoice(UUID.randomUUID(),"Zed",true);
        var c = new PlayerChoice(UUID.randomUUID(),"Alice",false);
        assertEquals(List.of(b,a), Candidates.sorted(List.of(a,b,a)));
        assertEquals(2,Candidates.sorted(List.of(a,c)).size());
        assertEquals(List.of(a),Candidates.filter(List.of(a,b),"LiC"));
        assertEquals(List.of(b),Candidates.filter(List.of(a,b),b.id().toString()));
    }
}
