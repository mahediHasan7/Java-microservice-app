package org.mahedi.order.mapper;

import org.mahedi.order.dto.OrderItemResponseDto;
import org.mahedi.order.dto.OrderResponseDto;
import org.mahedi.order.dto.ShippingAddressDto;
import org.mahedi.order.dto.ShippingAddressResponseDto;
import org.mahedi.order.entity.Order;
import org.mahedi.order.entity.OrderItem;
import org.mahedi.order.entity.ShippingAddress;
import org.modelmapper.ModelMapper;
import org.modelmapper.convention.MatchingStrategies;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderMapper {

    private final ModelMapper modelMapper;

    public OrderMapper() {
        modelMapper = new ModelMapper();
        modelMapper.getConfiguration().setMatchingStrategy(MatchingStrategies.STRICT);
    }

    public ShippingAddress toShippingAddressEntity(ShippingAddressDto shippingAddress) {
        return modelMapper.map(shippingAddress, ShippingAddress.class);
    }

    public OrderResponseDto toResponseDto(Order order) {
        OrderResponseDto orderResponseDto = modelMapper.map(order, OrderResponseDto.class);

        ShippingAddress shippingAddress = order.getShippingAddress();
        if (shippingAddress != null) {
            ShippingAddressResponseDto shippingAddressResponseDto = modelMapper.map(shippingAddress, ShippingAddressResponseDto.class);
            orderResponseDto.setShippingAddress(shippingAddressResponseDto);
        }

        List<OrderItem> orderItems = order.getOrderItems();
        if (orderItems != null) {
            List<OrderItemResponseDto> orderItemResponseDtos = orderItems.stream()
                    .map(orderItem -> modelMapper.map(orderItem, OrderItemResponseDto.class))
                    .toList();
            orderResponseDto.setOrderItems(orderItemResponseDtos);
        }

        return orderResponseDto;
    }


}
