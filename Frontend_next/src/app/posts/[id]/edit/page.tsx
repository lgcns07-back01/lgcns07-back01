"use client";
import {useParams} from 'next/navigation';
import {DraftEditor} from '@/components/draft-editor';
export default function Page(){const {id}=useParams<{id:string}>();return <DraftEditor postId={Number(id)}/>;}
