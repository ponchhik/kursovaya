package powergrid.server;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import powergrid.model.GridSnapshot;
import powergrid.model.PowerGridController;
import powergrid.net.AddConsumerRequest;
import powergrid.net.EventsResponse;
import powergrid.net.IdResponse;

// REST API
@RestController
@RequestMapping("/api")
public class GridRestController {

    private final PowerGridController grid;
    private final EventLog log;

    public GridRestController(PowerGridController grid, EventLog log) {
        this.grid = grid;
        this.log = log;
    }

    @GetMapping("/snapshot")
    public GridSnapshot snapshot() {
        return grid.getSnapshot();
    }

    @GetMapping("/events")
    public EventsResponse events(@RequestParam(name = "after", defaultValue = "0") long after) {
        return log.after(after);
    }

    @PostMapping("/consumers")
    public IdResponse addConsumer(@RequestBody AddConsumerRequest request) {
        return new IdResponse(grid.addConsumer(request.type(), request.name(), request.ratedPower()));
    }

    @DeleteMapping("/consumers/{id}")
    public boolean removeConsumer(@PathVariable("id") int id) {
        return grid.removeConsumer(id);
    }

    @PostMapping("/consumers/{id}/on")
    public void setConsumerOn(@PathVariable("id") int id, @RequestParam("value") boolean on) {
        grid.setConsumerOn(id, on);
    }

    @PostMapping("/consumers/{id}/power")
    public void setConsumerPower(@PathVariable("id") int id, @RequestParam("watts") double watts) {
        grid.setConsumerPower(id, watts);
    }

    @PostMapping("/grid/on")
    public void setGridOn(@RequestParam("value") boolean on) {
        grid.setGridOn(on);
    }

    @PostMapping("/grid/limit")
    public void setPowerLimit(@RequestParam("watts") double watts) {
        grid.setPowerLimit(watts);
    }

    @PostMapping("/grid/timescale")
    public void setTimeScale(@RequestParam("scale") double scale) {
        grid.setTimeScale(scale);
    }
}
