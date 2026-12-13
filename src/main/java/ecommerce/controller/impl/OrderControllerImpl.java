package ecommerce.controller.impl;

import org.springframework.security.access.prepost.PreAuthorize;
import ecommerce.controller.OrderController;
import ecommerce.dto.GenericResponseDto;
import ecommerce.dto.OrderDto;
import ecommerce.dto.order.OrderConfirmationResponse;
import ecommerce.dto.order.OrderRequest;
import ecommerce.dto.pageResponse.OrderResponse;
import ecommerce.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/order")
public class OrderControllerImpl implements OrderController {

    private final OrderService orderService;

    public OrderControllerImpl(OrderService orderService) {
        this.orderService = orderService;
    }

    @Override
    @PostMapping("/placeOrder")
    public ResponseEntity<?> placeOrder(HttpServletRequest servletRequest, @Valid @RequestBody OrderRequest orderRequest) {

        Long order = orderService.placeOrder(servletRequest, orderRequest);
        return new ResponseEntity<>(GenericResponseDto.success("Order placed successfully", order, HttpStatus.CREATED.value()), HttpStatus.CREATED);
    }

    @Override
    @GetMapping("/{id}")
    public ResponseEntity<?> getOrderById(HttpServletRequest servletRequest, @PathVariable Long id) {
        try {
            OrderConfirmationResponse order = orderService.getOrderById(servletRequest, id);
            return new ResponseEntity<>(GenericResponseDto.success("Order information fetched successfully", order, HttpStatus.OK.value()), HttpStatus.OK);
        } catch (Exception e) {
            return new ResponseEntity<>(GenericResponseDto.error("Order fetching error", e.getMessage(), HttpStatus.BAD_REQUEST.value()), HttpStatus.BAD_REQUEST);
        }
    }

    @Override
    @PreAuthorize("@perm.has(authentication, 4)")
    @PutMapping("/update/{orderId}")
    public ResponseEntity<?> update(@Valid @RequestBody OrderDto orderDto, @PathVariable Long orderId) {

        OrderDto updatedOrder = orderService.update(orderDto, orderId);
        return new ResponseEntity<>(updatedOrder, HttpStatus.OK);
    }

    @Override
    @PreAuthorize("@perm.has(authentication, 4)")
    @GetMapping("/search")
    public ResponseEntity<?> search(@RequestParam(defaultValue = "0") int pageNo,
                                    @RequestParam(defaultValue = "10") int pageSize,
                                    @RequestParam(defaultValue = "id") String sortBy,
                                    @RequestParam(defaultValue = "") String query) {

        OrderResponse response = orderService.search(pageNo, pageSize, sortBy, query);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @Override
    @PreAuthorize("@perm.has(authentication, 4)")
    @DeleteMapping("/delete/{orderId}")
    public ResponseEntity<?> delete(@PathVariable Long orderId) {

        String message = orderService.delete(orderId);
        return new ResponseEntity<>(message, HttpStatus.OK);
    }

    @Override
    @GetMapping("/myOrders")
    public ResponseEntity<?> myOrders(HttpServletRequest servletRequest,
                                      @RequestParam(defaultValue = "0") int pageNo,
                                      @RequestParam(defaultValue = "10") int pageSize) {

        OrderResponse response = orderService.myOrders(servletRequest, pageNo, pageSize);
        return new ResponseEntity<>(GenericResponseDto.success("My orders ", response, HttpStatus.OK.value()), HttpStatus.OK);
    }

    @GetMapping("/{orderId}/invoice/download")
    public ResponseEntity<byte[]> downloadInvoice(HttpServletRequest servletRequest, @PathVariable Long orderId) {
        byte[] pdfBytes = orderService.generateInvoice(servletRequest, orderId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + orderId + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
}
