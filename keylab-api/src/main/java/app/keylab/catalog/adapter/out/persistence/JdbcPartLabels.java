package app.keylab.catalog.adapter.out.persistence;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import app.keylab.catalog.CatalogApi.KeycapSetName;
import app.keylab.catalog.CatalogApi.ModChoice;
import app.keylab.catalog.CatalogApi.PartNames;
import app.keylab.catalog.CatalogApi.PartsChoice;
import app.keylab.catalog.CatalogApi.SwitchName;
import app.keylab.catalog.domain.PartLabels;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * {@link PartLabels} in the catalog tables, whatever a part's status: a build
 * saved before a part was retired still names it. Drafts are left out, since
 * no build can have saved one.
 */
@Repository
class JdbcPartLabels implements PartLabels {

    private final JdbcClient jdbc;

    JdbcPartLabels(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public PartNames names(PartsChoice parts) {
        SwitchName switchPart = parts.switchSlug() == null ? null : jdbc
            .sql("SELECT name, type, stem_color, force_g FROM catalog.switches WHERE slug = ? AND status <> 'draft'")
            .param(parts.switchSlug())
            .query((rs, n) -> new SwitchName(rs.getString("name"), rs.getString("type"), rs.getString("stem_color"),
                    rs.getBigDecimal("force_g")))
            .optional()
            .orElse(null);
        KeycapSetName keycapSet = parts.keycapSet() == null ? null : jdbc
            .sql("""
                    SELECT name, material, profile, alpha_hex, mod_hex, accent_hex
                    FROM catalog.keycap_sets WHERE slug = ? AND status <> 'draft'""")
            .param(parts.keycapSet())
            .query((rs, n) -> new KeycapSetName(rs.getString("name"), rs.getString("material"),
                    rs.getString("profile"), rs.getString("alpha_hex"), rs.getString("mod_hex"),
                    rs.getString("accent_hex")))
            .optional()
            .orElse(null);
        List<String> modSlugs = parts.mods().stream().map(ModChoice::slug).toList();
        Map<String, String> mods = new HashMap<>();
        if (!modSlugs.isEmpty()) {
            jdbc.sql("SELECT slug, name FROM catalog.mods WHERE slug IN (:slugs)")
                .param("slugs", modSlugs)
                .query((rs, n) -> Map.entry(rs.getString("slug"), rs.getString("name")))
                .list()
                .forEach((e) -> mods.put(e.getKey(), e.getValue()));
        }
        return new PartNames(switchPart, keycapSet, name("case_materials", parts.caseMaterial()),
                name("plates", parts.plate()), name("mounts", parts.mount()), mods);
    }

    /** {@code table} is one of three fixed names, never from a request. */
    private String name(String table, String id) {
        if (id == null) {
            return null;
        }
        Optional<String> found = jdbc.sql("SELECT name FROM catalog." + table + " WHERE id = ?")
            .param(id)
            .query(String.class)
            .optional();
        return found.orElse(null);
    }
}
