package com.snowCool.serviceImpl;

import com.snowCool.exception.CustomException;
import com.snowCool.model.GoodsItems;
import com.snowCool.repositories.GoodsItemsRepository;
import com.snowCool.service.GoodsItemsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GoodsItemsServiceImpl implements GoodsItemsService {
    @Autowired
    private GoodsItemsRepository goodsItemsRepository;

    @Override
    public GoodsItems createGoodsItem(GoodsItems item) {
        return goodsItemsRepository.save(item);
    }

    @Override
    public GoodsItems getGoodsItem(int id) {
        GoodsItems goodsItems =  goodsItemsRepository.findById(id).orElse(null);
        
        if(goodsItems != null)
        {
        	return goodsItems;
        }	
        else
        {
        	throw new CustomException("Item with id : "+id+ "is not present", null);
        }
    }
    
    @Override
    public List<GoodsItems> getAllGoodsItems() {
        List<GoodsItems> goodsItemsList =  goodsItemsRepository.findAll();
        
        if(!goodsItemsList.isEmpty())
        {
        	return goodsItemsList;
        }
        else
        {
        	throw new CustomException("Items Not Present", HttpStatus.NOT_FOUND);
        }
    }

    @Override
    public GoodsItems updateGoodsItem(int id, GoodsItems item) {
        Optional<GoodsItems> existing = goodsItemsRepository.findById(id);
        if (existing.isPresent()) {
            GoodsItems goodsItem = existing.get();
            goodsItem.setName(item.getName());
            return goodsItemsRepository.save(goodsItem);
        }
        else
        {
        	throw new CustomException("Falied to update item with id : "+id, HttpStatus.NOT_FOUND);
        }
        
    }

    @Override
    public void deleteGoodsItem(int id) {
        if(id != 0)
        {
        	goodsItemsRepository.deleteById(id);
        }
        else
        {
        	throw new CustomException("Failed To Delete Item with Id : "+id, HttpStatus.BAD_REQUEST);
        }
    }
}
