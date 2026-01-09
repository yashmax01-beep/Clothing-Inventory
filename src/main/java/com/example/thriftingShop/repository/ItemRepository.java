package com.example.thriftingShop.repository;



import com.example.thriftingShop.entity.Item;
import org.springframework.data.jpa.repository.JpaRepository;


public interface ItemRepository extends JpaRepository<Item, Long> {
}