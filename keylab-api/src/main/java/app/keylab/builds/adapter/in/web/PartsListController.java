package app.keylab.builds.adapter.in.web;

import java.util.List;

import app.keylab.builds.application.PartsLists;
import app.keylab.builds.domain.PartsList;
import app.keylab.builds.domain.PartsListView;
import app.keylab.shared.UserId;
import app.keylab.shared.concurrency.ETags;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * BLD-07 (US-10): a build's parts list, for the same people as BLD-03, with
 * {@code no-cache} and the build's row version as ETag. {@code unit} says
 * whether the quantity counts pieces ("72×") or sets ("1 set").
 */
@RestController
class PartsListController {

    private final PartsLists lists;

    PartsListController(PartsLists lists) {
        this.lists = lists;
    }

    record ItemView(String part, String name, int quantity, String unit, String note, String shopUrl) {
    }

    record PartsListBody(List<ItemView> items) {
    }

    @GetMapping("/v1/builds/{id}/parts-list")
    ResponseEntity<PartsListBody> get(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        PartsListView view = lists.partsList(jwt == null ? null : UserId.of(jwt).value(), BuildController.parse(id));
        CacheControl cache = view.isPublic() ? CacheControl.noCache().cachePublic()
                : CacheControl.noCache().cachePrivate();
        List<ItemView> items = view.list().items().stream().map(PartsListController::item).toList();
        return ResponseEntity.ok().cacheControl(cache).eTag(ETags.of(view.version())).body(new PartsListBody(items));
    }

    private static ItemView item(PartsList.Item item) {
        return new ItemView(item.part().wire(), item.name(), item.quantity(), item.unit().wire(), item.note(),
                item.shopUrl());
    }
}
